#!/usr/bin/env python3
"""Tests for the homie-tickets plugin. A stand-in script replaces ssh; no host is contacted.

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
import unittest
from pathlib import Path

from fastapi import FastAPI
from fastapi.testclient import TestClient

PLUGIN = Path(__file__).resolve().parent / "plugin"
PREFIX = "/api/plugins/homie-tickets"

# Reads what to do from a file next to it and records the arguments it got.
FAKE_SSH = """#!{python}
import json, sys, time
from pathlib import Path
here = Path(__file__).parent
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
        ssh = self.dir / "ssh"
        ssh.write_text(FAKE_SSH.format(python=sys.executable))
        ssh.chmod(ssh.stat().st_mode | stat.S_IXUSR)
        (self.dir / "key").write_text("not a real key")
        self.api = load_plugin()
        self.api.SSH = str(ssh)
        self.now = 1000.0
        self.api._cache = self.api._Cache(clock=lambda: self.now)
        self.settings = {"host": "dev.example", "user": "someone", "key_file": str(self.dir / "key")}
        self.api._settings = lambda: self.settings
        app = FastAPI()
        app.include_router(self.api.router, prefix=PREFIX)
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
            "/overview", "/overview?project=other", "/overview?project=homie%20--json",
            "/tickets/other/1", "/tickets/homie/0", "/tickets/homie/-1", "/tickets/homie/1a",
            "/tickets/homie/1%20umsetzen", "/tickets/homie/1%3Bid", "/tickets/homie/%D9%A1",
            "/tickets/homie/1%0A", "/tickets/homie/1234567890",
        ):
            with self.subTest(path=path):
                self.assert_error(self.get(path), 400, "bad_request")
        self.assertEqual(self.calls(), [])

    def test_only_get_is_routed(self):
        for method in ("post", "put", "delete"):
            self.assertEqual(getattr(self.client, method)(PREFIX + "/tickets/homie/1").status_code, 405)

    def test_unreachable(self):
        self.plan(stdout="", exit=255)
        self.assert_error(self.get(), 503, "dev_unreachable")

    def test_timeout(self):
        self.settings["timeout_seconds"] = 1
        self.plan(sleep=5)
        self.assert_error(self.get(), 504, "timeout")

    def test_helper_error_codes_are_kept(self):
        for number, (code, status) in enumerate(
            (("not_found", 404), ("github_unavailable", 502), ("bad_request", 400)), start=1
        ):
            with self.subTest(code=code):
                self.plan({"version": 1, "error": {"code": code, "message": "m"}}, exit=1)
                response = self.get(f"/tickets/homie/{number}")
                self.assert_error(response, status, code)
                self.assertEqual(response.json()["error"]["message"], "m")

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
                       {"port": "22"}, {"timeout_seconds": 0}):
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
            paths = (PREFIX + "/overview?project=homie", PREFIX + "/tickets/homie/1")
            for path in paths:
                self.assertEqual(client.get(path).status_code, 401)
                self.assertEqual(
                    client.get(path, headers={"X-Hermes-Session-Token": "wrong"}).status_code, 401)
            token = {"X-Hermes-Session-Token": web_server._SESSION_TOKEN}
            for path in paths:
                # Logged in, but nothing is configured: the route itself answers.
                response = client.get(path, headers=token)
                self.assertEqual(response.json()["error"]["code"], "helper_failed", response.text)


if __name__ == "__main__":
    unittest.main()
