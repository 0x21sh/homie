#!/usr/bin/env python3
"""Tests for the homie-tickets plugin. Stand-in scripts replace ssh and the local helper; no host is contacted.

Needs fastapi and httpx. The gateway login test also needs an importable hermes-agent.
"""
from __future__ import annotations

import importlib.util
import json
import os
import shutil
import stat
import sys
import tempfile
import threading
import time
import unittest
from pathlib import Path
from types import SimpleNamespace

from fastapi import FastAPI
from fastapi.testclient import TestClient

PLUGIN = Path(__file__).resolve().parent / "plugin"
PREFIX = "/api/plugins/homie-tickets"

# Reads what to do from a file next to it and records the arguments it got.
FAKE = """#!{python}
import json, sys, time
from pathlib import Path
here = Path(__file__).parent
with open(here / "stdin", "ab") as f:
    f.write(sys.stdin.buffer.read())
with open(here / "calls", "a") as f:
    f.write(json.dumps(sys.argv[1:]) + "\\n")
plan = json.loads((here / "plan").read_text())
time.sleep(plan["sleep"])
sys.stdout.write(plan["stdout"])
sys.stderr.write("secret-host: details\\n")
sys.exit(plan["exit"])
"""


def load_plugin():
    spec = importlib.util.spec_from_file_location("homie_tickets_api", PLUGIN / "dashboard" / "plugin_api.py")
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


class PluginTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.dir = Path(self.tmp.name)
        for name in ("ssh", "helper"):
            script = self.dir / name
            script.write_text(FAKE.format(python=sys.executable))
            script.chmod(script.stat().st_mode | stat.S_IXUSR)
        (self.dir / "key").write_text("not a real key")
        self.plugin_yaml = self.dir / "plugin.yaml"
        self.plugin_yaml.write_text("name: homie-tickets\nversion: 1.2.0\n")
        self.api = load_plugin()
        self.api.SSH = str(self.dir / "ssh")
        self.api.PLUGIN_YAML = self.plugin_yaml
        self.api.RUNNING_VERSION = "1.2.0"
        self.now = 1000.0
        self.api._cache = self.api._Cache(clock=lambda: self.now)
        self.settings = {"host": "dev.example", "user": "someone", "key_file": str(self.dir / "key")}
        self.api._settings = lambda: self.settings
        self.draft_calls = []
        self.draft_answer = {
            "title": "Add ticket creation",
            "body": "## Goal\n\nCreate tickets from the app.",
            "labels": ["enhancement"],
        }
        self.draft_error = None

        class FakeLlm:
            def __init__(self, owner):
                self.owner = owner

            async def astructured(self, instructions, inputs, **kwargs):
                self.owner.draft_calls.append((instructions, list(inputs), kwargs))
                if self.owner.draft_error is not None:
                    raise self.owner.draft_error
                return SimpleNamespace(data=self.owner.draft_answer, text=json.dumps(self.owner.draft_answer))

        self.dashboard = SimpleNamespace(services=SimpleNamespace(llm=FakeLlm(self)))
        app = FastAPI()
        app.include_router(self.api.build_router(self.dashboard), prefix=PREFIX)
        self.client = TestClient(app)
        self.plan()

    def plan(self, body=None, *, stdout=None, exit=0, sleep=0.0):
        text = json.dumps({"version": 1, "tickets": []} if body is None else body) if stdout is None else stdout
        (self.dir / "plan").write_text(json.dumps({"stdout": text, "exit": exit, "sleep": sleep}))

    def calls(self):
        path = self.dir / "calls"
        return [json.loads(line) for line in path.read_text().splitlines()] if path.exists() else []

    def get(self, path="/overview?project=homie"):
        return self.client.get(PREFIX + path)

    def assert_error(self, response, status, code):
        self.assertEqual(response.status_code, status, response.text)
        self.assertEqual(response.json()["version"], 1)
        self.assertEqual(response.json()["error"]["code"], code)
        self.assertNotIn("secret-host", response.text)

    def test_overview_and_detail_pass_helper_json_through(self):
        body = {"version": 1, "project": "homie", "tickets": [{"number": 7, "title": "Ümlaut"}]}
        self.plan(body)
        self.assertEqual(self.get().json(), body)
        self.assertEqual(self.get("/tickets/homie/186").json(), body)
        self.assertEqual([c[-1] for c in self.calls()], ["uebersicht homie --json", "stand homie 186 --json"])

    def test_ssh_is_called_strictly(self):
        self.settings["mode"] = "ssh"
        self.settings["known_hosts_file"] = "/etc/known"
        self.get()
        argv = self.calls()[0]
        for option in ("BatchMode=yes", "StrictHostKeyChecking=yes", "IdentitiesOnly=yes",
                       "ConnectTimeout=5", "UserKnownHostsFile=/etc/known"):
            self.assertIn(option, argv)
        self.assertEqual(argv[:2], ["-F", "/dev/null"])
        self.assertEqual(argv[-3:-1], ["--", "dev.example"])
        self.assertEqual(argv[argv.index("-i") + 1], str(self.dir / "key"))

    def test_invalid_input_never_reaches_ssh(self):
        for path in (
            "/overview", "/overview?project=homie%20--json", "/overview?project=-x",
            "/overview?project=..", "/overview?project=a%2Fb", "/overview?project=" + "a" * 65,
            "/overview?project=%3Ax", "/overview?project=a%3Ab%2Fc",
            "/tickets/other%20--json/1", "/tickets/-x/1", "/tickets/homie/0", "/tickets/homie/-1",
            "/tickets/homie/1a", "/tickets/homie/1%20umsetzen", "/tickets/homie/1%3Bid",
            "/tickets/homie/%D9%A1", "/tickets/homie/1%0A", "/tickets/homie/1234567890",
        ):
            with self.subTest(path=path):
                self.assert_error(self.get(path), 400, "bad_request")
        self.assertEqual(self.calls(), [])

    def test_any_project_is_forwarded_as_fixed_commands(self):
        self.get("/overview?project=webshop")
        self.get("/tickets/webshop/7")
        self.assertEqual(
            [c[-1] for c in self.calls()],
            ["uebersicht webshop --json", "stand webshop 7 --json"],
        )
        self.client.put(PREFIX + "/tickets/my.project-1/7/assignee")
        self.assertEqual(self.calls()[-1][-1], "zuweisen my.project-1 7 --json")

    def test_colon_project_keys_are_forwarded(self):
        key = "mcp:42d8187a-0323-4c31-9ab4-00a61dfea4d6"
        self.get(f"/overview?project={key}")
        self.get(f"/tickets/{key}/7")
        self.assertEqual(
            [c[-1] for c in self.calls()],
            [f"uebersicht {key} --json", f"stand {key} 7 --json"],
        )
        self.now += 100
        self.get("/overview?project=" + key.replace(":", "%3A"))
        self.assertEqual(
            [c[-1] for c in self.calls()],
            [f"uebersicht {key} --json", f"stand {key} 7 --json", f"uebersicht {key} --json"],
        )

    def write(self, method, path, **kwargs):
        return self.client.request(method, PREFIX + "/tickets/homie/" + path, **kwargs)

    def stdin(self):
        path = self.dir / "stdin"
        return path.read_bytes().decode() if path.exists() else ""

    def test_write_routes_send_fixed_commands(self):
        text = "uebersicht homie; $(id) \"ü\"\nzweite Zeile"
        for method, path, kwargs in (
            ("PUT", "7/assignee", {}),
            ("DELETE", "7/assignee", {}),
            ("POST", "7/start", {"json": {"model": "opus"}}),
            ("POST", "7/messages", {"json": {"text": text}}),
            ("POST", "7/merge", {}),
        ):
            self.assertEqual(self.write(method, path, **kwargs).status_code, 200)
        self.assertEqual(
            [c[-1] for c in self.calls()],
            ["zuweisen homie 7 --json", "freigeben homie 7 --json", "umsetzen homie 7 opus --json",
             "antwort homie 7 --json", "merge homie 7 --json"])
        # Only the message call leaves stdin open, and the text travels there alone.
        self.assertEqual(["-n" in c for c in self.calls()], [True, True, True, False, True])
        self.assertEqual(self.stdin(), text)
        self.assertNotIn("zweite Zeile", json.dumps(self.calls()))

    def test_local_mode_calls_helper_without_shell(self):
        self.settings = {"mode": "local", "helper_path": str(self.dir / "helper")}
        self.api.SSH = str(self.dir / "nope")  # must not be used
        body = {"version": 1, "project": "webshop", "tickets": []}
        self.plan(body)
        self.assertEqual(self.get("/overview?project=webshop").json(), body)
        text = "$(id); rm -rf /; \"ü\""
        response = self.client.post(PREFIX + "/tickets/webshop/7/messages", json={"text": text})
        self.assertEqual(response.status_code, 200)
        self.assertEqual(
            self.calls(),
            [["uebersicht", "webshop", "--json"], ["antwort", "webshop", "7", "--json"]],
        )
        self.assertEqual(self.stdin(), text)

    def test_local_mode_errors(self):
        self.api.SSH = str(self.dir / "nope")
        for settings in (
            {"mode": "local", "helper_path": str(self.dir / "missing")},
            {"mode": "local", "helper_path": ""},
            {"mode": "other", "host": "dev.example", "user": "someone", "key_file": str(self.dir / "key")},
        ):
            with self.subTest(settings=settings):
                self.settings = settings
                self.assert_error(self.get(), 502, "helper_failed")
        self.assertEqual(self.calls(), [])
        self.settings = {"mode": "local", "helper_path": str(self.dir / "helper")}
        self.plan(stdout="", exit=255)
        self.assert_error(self.get(), 502, "helper_failed")  # 255 is not an SSH failure here
        self.assertEqual(len(self.calls()), 1)

    def test_local_mode_timeout_is_not_retried(self):
        self.settings = {"mode": "local", "helper_path": str(self.dir / "helper"), "timeout_seconds": 1}
        self.plan(sleep=5)
        self.assert_error(self.write("POST", "1/start", json={"model": "opus"}), 504, "timeout")
        self.assertEqual(len(self.calls()), 1)

    def test_start_passes_validated_issue_state_as_helper_options(self):
        stamp = "2027-01-01T00:00:00Z"
        cases = [
            ({"model": "opus", "updatedAt": stamp}, ["--updated-at", stamp]),
            ({"model": "opus", "foreignConfirmed": True}, ["--confirm-foreign"]),
            ({"model": "opus", "updatedAt": stamp, "foreignConfirmed": False}, ["--updated-at", stamp]),
            ({"model": "opus", "updatedAt": stamp, "foreignConfirmed": True},
             ["--updated-at", stamp, "--confirm-foreign"]),
        ]
        for body, options in cases:
            with self.subTest(body=body):
                self.assertEqual(self.write("POST", "1/start", json=body).status_code, 200)
                self.assertEqual(self.calls()[-1][-1],
                                 " ".join(["umsetzen", "homie", "1", "opus", *options, "--json"]))
                self.assertIn("-n", self.calls()[-1])

    def test_invalid_write_never_reaches_ssh(self):
        cases = [("PUT", "0/assignee", {}), ("DELETE", "1%3Bid/assignee", {}),
                 ("POST", "x/start", {"json": {"model": "opus"}})]
        for body in ({}, [], {"model": 1}, {"model": ""}, {"model": "opus --json"}, {"model": "opus\n"}):
            cases.append(("POST", "1/start", {"json": body}))
        for extra in ({"updatedAt": 1}, {"updatedAt": None}, {"updatedAt": "gestern"}, {"updatedAt": "x" * 40},
                      {"updatedAt": "2027-01-01T00:00:00Z\n"}, {"foreignConfirmed": "yes"},
                      {"foreignConfirmed": 1}):
            cases.append(("POST", "1/start", {"json": {"model": "opus", **extra}}))
        for body in ({}, {"text": " \n "}, {"text": ["a"]}, {"text": "a" * 20_001}):
            cases.append(("POST", "1/messages", {"json": body}))
        cases.append(("POST", "1/messages", {"content": b'{"text": "\\ud800"}',
                                             "headers": {"Content-Type": "application/json"}}))
        cases.append(("POST", "1/messages", {"content": b"{", "headers": {"Content-Type": "application/json"}}))
        # What a cross-site form could send.
        cases.append(("POST", "1/start", {"content": b'{"model": "opus"}', "headers": {"Content-Type": "text/plain"}}))
        for method, path, kwargs in cases:
            with self.subTest(method=method, path=path, kwargs=str(kwargs)[:60]):
                self.assert_error(self.write(method, path, **kwargs), 400, "bad_request")
        self.assertEqual(self.calls(), [])

    def test_writes_are_not_cached_and_refresh_reads(self):
        self.get()
        self.write("PUT", "1/assignee")
        self.write("PUT", "1/assignee")
        self.get()
        self.assertEqual(len(self.calls()), 4)

    def test_read_running_during_a_write_is_not_cached(self):
        def load():
            self.api._cache.clear()  # a write happens while this read runs
            return "old"

        self.assertEqual(self.api._cache.get(("k",), 10, load), "old")
        self.assertEqual(self.api._cache.get(("k",), 10, lambda: "new"), "new")

    def test_write_timeout_is_not_retried(self):
        self.settings["timeout_seconds"] = 1
        self.plan(sleep=5)
        self.assert_error(self.write("POST", "1/start", json={"model": "opus"}), 504, "timeout")
        self.assertEqual(len(self.calls()), 1)

    def test_draft_calls_model_with_known_labels_and_returns_editable_draft(self):
        self.plan({"version": 1, "project": "homie", "labels": ["enhancement", "tickets", "bug"]})
        self.draft_answer = {
            "title": "  Add ticket creation  ",
            "body": "## Goal\n\nCreate tickets from the app.",
            "labels": ["enhancement", "invented", "bug"],
        }
        response = self.client.post(PREFIX + "/draft", json={"project": "homie", "text": "Bitte Ticket anlegen"})
        self.assertEqual(response.status_code, 200, response.text)
        body = response.json()
        self.assertEqual(body["version"], 1)
        self.assertEqual(body["promptVersion"], "ticket-draft-v1")
        self.assertEqual(body["draft"]["title"], "Add ticket creation")
        self.assertEqual(body["draft"]["labels"], ["enhancement", "bug"])
        self.assertEqual(len(self.draft_calls), 1)
        instructions, inputs, kwargs = self.draft_calls[0]
        self.assertEqual(inputs, ["Bitte Ticket anlegen"])
        self.assertIn("enhancement, tickets, bug", instructions)
        self.assertIn("English", kwargs["system"])
        self.assertEqual(kwargs["purpose"], "homie-tickets draft")
        self.assertEqual(kwargs["timeout"], 60)
        self.assertEqual([c[-1] for c in self.calls()], ["labels homie --json"])

    def test_draft_works_without_labels_and_is_not_cached(self):
        self.plan(stdout="not json", exit=1)
        for _ in range(2):
            response = self.client.post(PREFIX + "/draft", json={"project": "homie", "text": "note"})
            self.assertEqual(response.status_code, 200, response.text)
            self.assertEqual(response.json()["draft"]["labels"], [])
        self.assertEqual(len(self.draft_calls), 2)
        self.assertIn("(none)", self.draft_calls[0][0])

    def test_draft_errors_are_mapped(self):
        self.plan({"version": 1, "project": "homie", "labels": []})
        bad = [
            {},
            {"project": "-x", "text": "x"},
            {"project": "a/b", "text": "x"},
            {"project": "homie", "text": " "},
            {"project": "homie", "text": "x" * 20_001},
            {"project": "homie", "text": ["x"]},
        ]
        for body in bad:
            with self.subTest(body=str(body)[:60]):
                self.assert_error(self.client.post(PREFIX + "/draft", json=body), 400, "bad_request")
        self.assertEqual(self.draft_calls, [])

        self.draft_error = TimeoutError()
        self.assert_error(self.client.post(PREFIX + "/draft", json={"project": "homie", "text": "x"}), 504, "timeout")
        self.draft_error = RuntimeError("no model")
        self.assert_error(
            self.client.post(PREFIX + "/draft", json={"project": "homie", "text": "x"}), 503, "model_unavailable"
        )
        self.draft_error = None
        for answer in (
            {"title": "", "body": "b", "labels": []},
            {"title": "t", "body": " ", "labels": []},
            {"title": "t" * 301, "body": "b", "labels": []},
            {"title": "t", "body": "b" * 20_001, "labels": []},
        ):
            self.draft_answer = answer
            self.assert_error(
                self.client.post(PREFIX + "/draft", json={"project": "homie", "text": "x"}), 502, "draft_failed"
            )
        self.draft_answer = "nope"
        self.assert_error(
            self.client.post(PREFIX + "/draft", json={"project": "homie", "text": "x"}), 502, "draft_failed"
        )
        # A cross-site form is refused before the model is called.
        calls = len(self.draft_calls)
        response = self.client.post(
            PREFIX + "/draft",
            content=b'{"project":"homie","text":"x"}',
            headers={"Content-Type": "text/plain"},
        )
        self.assert_error(response, 400, "bad_request")
        self.assertEqual(len(self.draft_calls), calls)

    def test_create_ticket_passes_json_on_stdin_and_never_caches(self):
        created = {"version": 1, "project": "homie", "number": 204, "url": "https://github.com/0x21sh/homie/issues/204"}
        self.plan(created)
        body = {
            "project": "homie",
            "title": "  Add ticket creation  ",
            "body": "## Goal\n\nCreate tickets.",
            "labels": ["enhancement", "bug", "bug"],
        }
        response = self.client.post(PREFIX + "/tickets", json=body)
        self.assertEqual(response.status_code, 200, response.text)
        self.assertEqual(response.json(), created)
        self.assertEqual([c[-1] for c in self.calls()], ["issue homie --json"])
        self.assertNotIn("-n", self.calls()[0])
        self.assertEqual(
            json.loads(self.stdin()),
            {"title": "Add ticket creation", "body": "## Goal\n\nCreate tickets.", "labels": ["enhancement", "bug"]},
        )
        # A second create is a second write, not a cached answer.
        self.client.post(PREFIX + "/tickets", json=body)
        self.assertEqual(len(self.calls()), 2)

    def test_invalid_create_never_reaches_ssh(self):
        cases = [
            {},
            {"project": "-x", "title": "t", "body": "b"},
            {"project": "a/b", "title": "t", "body": "b"},
            {"project": "homie", "title": " ", "body": "b"},
            {"project": "homie", "title": "t", "body": " "},
            {"project": "homie", "title": "t" * 301, "body": "b"},
            {"project": "homie", "title": "t", "body": "b" * 20_001},
            {"project": "homie", "title": "t", "body": "b", "labels": "bug"},
            {"project": "homie", "title": "t", "body": "b", "labels": ["a"] * 11},
            {"project": "homie", "title": "t\nx", "body": "b"},
            {"project": "homie", "title": "t", "body": "b", "labels": ["bad\nlabel"]},
            {"project": "homie", "title": "t", "body": "b", "labels": [1]},
        ]
        for body in cases:
            with self.subTest(body=str(body)[:70]):
                self.assert_error(self.client.post(PREFIX + "/tickets", json=body), 400, "bad_request")
        self.assert_error(
            self.client.post(
                PREFIX + "/tickets",
                content=b'{"project":"homie","title":"t","body":"b"}',
                headers={"Content-Type": "text/plain"},
            ),
            400,
            "bad_request",
        )
        surrogate = b'{"project":"homie","title":"\\ud800","body":"b"}'
        self.assert_error(
            self.client.post(PREFIX + "/tickets", content=surrogate, headers={"Content-Type": "application/json"}),
            400,
            "bad_request",
        )
        self.assertEqual(self.calls(), [])

    def test_create_keeps_helper_error_codes(self):
        self.plan({"version": 1, "error": {"code": "bad_request", "message": "unknown label"}}, exit=1)
        self.assert_error(
            self.client.post(PREFIX + "/tickets", json={"project": "homie", "title": "t", "body": "b"}),
            400,
            "bad_request",
        )

    def test_edit_ticket_passes_json_on_stdin_and_never_caches(self):
        edited = {"version": 1, "project": "homie", "number": 7}
        self.plan(edited)
        body = {
            "title": "  Neuer Titel  ",
            "body": "## Goal\n\nUpdated.",
            "labels": ["enhancement", "bug", "bug"],
        }
        response = self.client.put(PREFIX + "/tickets/homie/7", json=body)
        self.assertEqual(response.status_code, 200, response.text)
        self.assertEqual(response.json(), edited)
        self.assertEqual([c[-1] for c in self.calls()], ["bearbeiten homie 7 --json"])
        self.assertNotIn("-n", self.calls()[0])
        self.assertEqual(
            json.loads(self.stdin()),
            {"title": "Neuer Titel", "body": "## Goal\n\nUpdated.", "labels": ["enhancement", "bug"]},
        )
        self.client.put(PREFIX + "/tickets/homie/7", json=body)
        self.assertEqual(len(self.calls()), 2)

    def test_edit_ticket_invalid_input_never_reaches_ssh(self):
        cases = [
            {},
            {"title": " ", "body": "b"},
            {"title": "t", "body": " "},
            {"title": "t" * 301, "body": "b"},
            {"title": "t", "body": "b" * 20_001},
            {"title": "t", "body": "b", "labels": "bug"},
            {"title": "t", "body": "b", "labels": ["a"] * 11},
            {"title": "t\nx", "body": "b"},
            {"title": "t", "body": "b", "labels": ["bad\nlabel"]},
            {"title": "t", "body": "b", "labels": [1]},
        ]
        for body in cases:
            with self.subTest(body=str(body)[:70]):
                self.assert_error(self.client.put(PREFIX + "/tickets/homie/7", json=body), 400, "bad_request")
        for path, body in (
            ("/tickets/-x/7", {"title": "t", "body": "b"}),
            ("/tickets/homie/x", {"title": "t", "body": "b"}),
            ("/tickets/homie/0", {"title": "t", "body": "b"}),
        ):
            with self.subTest(path=path):
                self.assert_error(self.client.put(PREFIX + path, json=body), 400, "bad_request")
        self.assert_error(
            self.client.put(
                PREFIX + "/tickets/homie/7",
                content=b'{"title":"t","body":"b"}',
                headers={"Content-Type": "text/plain"},
            ),
            400,
            "bad_request",
        )
        surrogate = b'{"title":"\\ud800","body":"b"}'
        self.assert_error(
            self.client.put(PREFIX + "/tickets/homie/7", content=surrogate,
                            headers={"Content-Type": "application/json"}),
            400,
            "bad_request",
        )
        self.assertEqual(self.calls(), [])

    def test_edit_keeps_helper_error_codes_and_old_helper_fails_cleanly(self):
        self.plan({"version": 1, "error": {"code": "bad_request", "message": "unknown label"}}, exit=1)
        self.assert_error(
            self.client.put(PREFIX + "/tickets/homie/7", json={"title": "t", "body": "b"}),
            400,
            "bad_request",
        )
        # An old helper without the edit action answers with plain text and exit 1.
        self.plan(stdout="FEHLER: unbekannte Aktion", exit=1)
        response = self.client.put(PREFIX + "/tickets/homie/7", json={"title": "t", "body": "b"})
        self.assert_error(response, 502, "helper_failed")

    def test_unreachable(self):
        self.plan(stdout="", exit=255)
        self.assert_error(self.get(), 503, "dev_unreachable")

    def test_timeout(self):
        self.settings["timeout_seconds"] = 1
        self.plan(sleep=5)
        self.assert_error(self.get(), 504, "timeout")

    def test_helper_error_codes_are_kept(self):
        for number, (code, status) in enumerate(
            (("not_found", 404), ("not_allowed", 403), ("github_unavailable", 502), ("bad_request", 400),
             ("slots_full", 409), ("already_started", 409), ("not_started", 409), ("issue_changed", 409),
             ("foreign_author", 409), ("not_mergeable", 409), ("no_write_permission", 403), ("t3_unavailable", 503)),
            start=1,
        ):
            with self.subTest(code=code):
                self.plan({"version": 1, "error": {"code": code, "message": "m"}}, exit=1)
                response = self.get(f"/tickets/homie/{number}")
                self.assert_error(response, status, code)
                self.assertEqual(response.json()["error"]["message"], "m")

    def test_unapproved_project_is_rejected_on_every_write_route(self):
        self.plan({"version": 1, "error": {"code": "not_allowed", "message": "Project is not allowed"}}, exit=1)
        for method, path, kwargs in (
            ("PUT", "7/assignee", {}),
            ("DELETE", "7/assignee", {}),
            ("PUT", "7", {"json": {"title": "t", "body": "b"}}),
            ("POST", "7/start", {"json": {"model": "opus"}}),
            ("POST", "7/messages", {"json": {"text": "hallo"}}),
            ("POST", "7/merge", {}),
        ):
            with self.subTest(method=method, path=path):
                response = self.write(method, path, **kwargs)
                self.assert_error(response, 403, "not_allowed")
                self.assertEqual(response.json()["error"]["message"], "Project is not allowed")
        self.assertEqual(len(self.calls()), 6)

    def test_projects_adds_versions_and_passes_fields_through(self):
        body = {
            "version": 1,
            "helperVersion": "0.3.0",
            "projects": [{
                "key": "homie",
                "name": "homie",
                "repo": "0x21sh/homie",
                "permission": "WRITE",
                "canStart": False,
                "reason": "not allowed",
            }],
        }
        self.plan(body)
        response = self.get("/projects")
        self.assertEqual(response.status_code, 200, response.text)
        self.assertEqual(
            response.json(),
            body | {"runningVersion": "1.2.0", "installedVersion": "1.2.0", "requiredHelperVersion": "0.4.0"},
        )
        self.assertEqual([c[-1] for c in self.calls()], ["projekte --json"])

    def test_installed_version_changes_without_restart(self):
        self.plan({"version": 1, "helperVersion": "0.3.0", "projects": []})
        first = self.get("/projects").json()
        self.assertEqual(first["runningVersion"], "1.2.0")
        self.assertEqual(first["installedVersion"], "1.2.0")
        self.plugin_yaml.write_text("name: homie-tickets\nversion: 1.3.0\n")
        second = self.get("/projects").json()
        self.assertEqual(second["runningVersion"], "1.2.0")
        self.assertEqual(second["installedVersion"], "1.3.0")
        self.assertEqual(len(self.calls()), 1)  # helper answer from cache, version still fresh

    def test_projects_without_helper_version_reports_null(self):
        self.plan({"version": 1, "projects": []})
        self.assertIsNone(self.get("/projects").json()["helperVersion"])

    def test_check_returns_failed_checks_and_versions(self):
        body = {
            "version": 1,
            "ok": False,
            "helperVersion": "0.3.0",
            "checks": [{"name": "gh", "ok": False, "message": "gh ist nicht angemeldet", "nextStep": "gh auth login"}],
        }
        self.plan(body, exit=1)
        response = self.get("/check")
        self.assertEqual(response.status_code, 200, response.text)
        self.assertEqual(
            response.json(),
            body | {"runningVersion": "1.2.0", "installedVersion": "1.2.0", "requiredHelperVersion": "0.4.0"},
        )
        self.assertEqual([c[-1] for c in self.calls()], ["check --json"])

    def test_check_rejects_broken_helper_output(self):
        for number, plan in enumerate((
            dict(stdout="Traceback", exit=1),
            dict(body={"version": 1, "ok": True}, exit=0),
            dict(body={"version": 2, "ok": True, "checks": []}, exit=0),
        ), start=1):
            with self.subTest(number=number):
                self.plan(**plan)
                self.assert_error(self.get("/check"), 502, "helper_failed")

    def test_broken_helper(self):
        cases = {
            "crash": dict(stdout="Traceback", exit=1),
            "text instead of JSON": dict(stdout="FEHLER: unbekannte Aktion"),
            "empty": dict(stdout=""),
            "not an object": dict(stdout="[1]"),
            "other version": dict(body={"version": 2}),
            "unknown code": dict(body={"version": 1, "error": {"code": "new", "message": "m"}}, exit=1),
            "error body with exit 0": dict(body={"version": 1, "error": "x"}),
            "data with exit 1": dict(body={"version": 1}, exit=1),
        }
        for number, (name, plan) in enumerate(cases.items(), start=1):
            with self.subTest(name):
                self.plan(**plan)
                self.assert_error(self.get(f"/tickets/homie/{number}"), 502, "helper_failed")

    def test_missing_or_unsafe_configuration(self):
        good = dict(self.settings)
        for change in ({"host": ""}, {"host": "-oProxyCommand=x"}, {"user": "a b"}, {"key_file": "/nope"},
                       {"port": "22"}, {"timeout_seconds": 0}, {"mode": "nope"}):
            with self.subTest(change=change):
                self.settings = good | change
                self.assert_error(self.get(), 502, "helper_failed")
        self.assertEqual(self.calls(), [])

    def test_missing_ssh_program(self):
        self.api.SSH = str(self.dir / "nope")
        self.assert_error(self.get(), 502, "helper_failed")

    def test_cache_expires_and_covers_errors(self):
        self.plan(stdout="", exit=255)
        self.get()
        self.plan()
        self.assertEqual(self.get().status_code, 503)
        self.assertEqual(len(self.calls()), 1)
        self.now += 10
        self.assertEqual(self.get().status_code, 200)
        self.assertEqual(len(self.calls()), 2)

    def test_concurrent_requests_share_one_call(self):
        self.plan(sleep=0.5)
        statuses = []
        threads = [threading.Thread(target=lambda: statuses.append(self.get().status_code)) for _ in range(5)]
        for thread in threads:
            thread.start()
        for thread in threads:
            thread.join()
        self.assertEqual(statuses, [200] * 5)
        self.assertEqual(len(self.calls()), 1)


@unittest.skipUnless(importlib.util.find_spec("hermes_cli"), "hermes-agent is not installed")
class GatewayLoginTest(unittest.TestCase):
    """Installs the plugin in a temporary Hermes home and asks the real dashboard app."""

    def test_routes_need_the_dashboard_login(self):
        with tempfile.TemporaryDirectory() as home:
            shutil.copytree(PLUGIN, Path(home) / "plugins" / "homie-tickets")
            (Path(home) / "config.yaml").write_text("plugins:\n  enabled: [homie-tickets]\n")
            os.environ["HERMES_HOME"] = home
            from hermes_cli import web_server

            client = TestClient(web_server.app, base_url="http://127.0.0.1")
            web_server.app.state.bound_host = None
            web_server.app.state.auth_required = False
            one = PREFIX + "/tickets/homie/1"
            old_routes = (("GET", PREFIX + "/projects", None), ("GET", PREFIX + "/check", None),
                          ("GET", PREFIX + "/overview?project=homie", None), ("GET", one, None),
                          ("PUT", one + "/assignee", None), ("DELETE", one + "/assignee", None),
                          ("POST", one + "/start", {"model": "opus"}), ("POST", one + "/messages", {"text": "x"}))
            new_routes = (("POST", PREFIX + "/draft", {"project": "homie", "text": "x"}),
                          ("POST", PREFIX + "/tickets", {"project": "homie", "title": "t", "body": "b"}))
            routes = old_routes + new_routes
            for method, path, body in routes:
                self.assertEqual(client.request(method, path, json=body).status_code, 401)
                wrong = {"X-Hermes-Session-Token": "wrong"}
                self.assertEqual(client.request(method, path, json=body, headers=wrong).status_code, 401)
            token = {"X-Hermes-Session-Token": web_server._SESSION_TOKEN}
            for method, path, body in old_routes:
                # Logged in, but nothing is configured: the route itself answers.
                response = client.request(method, path, json=body, headers=token)
                self.assertEqual(response.json()["error"]["code"], "helper_failed", response.text)
            for method, path, body in new_routes:
                # The new routes answer too (helper_failed for create, model_unavailable for draft without a model).
                response = client.request(method, path, json=body, headers=token)
                self.assertIn(response.json()["error"]["code"], {"helper_failed", "model_unavailable"}, response.text)


if __name__ == "__main__":
    unittest.main()
