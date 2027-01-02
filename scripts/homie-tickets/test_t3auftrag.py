"""python3 test_t3auftrag.py [pfad] – ohne Netz, ohne T3."""
import importlib.machinery, importlib.util, json, os, subprocess, sys, tempfile, unittest
from pathlib import Path

HERE = Path(__file__).resolve().parent
PATH = (sys.argv.pop(1) if len(sys.argv) > 1 and not sys.argv[1].startswith("-") and Path(sys.argv[1]).is_file()
        else str(HERE / "t3auftrag.py"))
sys.dont_write_bytecode = True
l = importlib.machinery.SourceFileLoader("t3auftrag", PATH)
a = importlib.util.module_from_spec(importlib.util.spec_from_loader("t3auftrag", l)); l.exec_module(a)

REPO = "0x21sh/homie"
KEY = f"github.com/{REPO}#"
PROMPT = ("Setze GitHub-Issue #{nr} aus {repo} um. Lies das Issue, teste die Änderung "
          "und öffne einen Pull Request mit 'Closes #{nr}'. Nicht mergen. "
          "Stelle Rückfragen, wenn etwas unklar ist.")
BASE_CONFIG = {
    "maxActive": 3,
    "defaultModel": "deepseek",
    "recommendation": {"complex": "sol", "default": "deepseek"},
    "prompt": PROMPT,
    "projects": {"homie": {"path": "/tmp/homie", "repo": REPO}},
    "models": {
        "opus": {"provider": "claudeAgent", "model": "claude-opus-5-6"},
        "sol": {"provider": "codex", "model": "gpt-6.2-sol"},
        "deepseek": {"provider": "opencode", "model": "tinfoil/deepseek-v4-1-flash"},
    },
}


def config_data(root, **overrides):
    data = json.loads(json.dumps(BASE_CONFIG))
    data["projects"]["homie"]["path"] = str(Path(root) / "work" / "homie")
    for key, value in overrides.items():
        if isinstance(value, dict) and isinstance(data.get(key), dict):
            data[key].update(value)
        else:
            data[key] = value
    return data


def write_config(path, root, **overrides):
    Path(path).write_text(json.dumps(config_data(root, **overrides)))
    return Path(path)


PR = {"taskId": "pull-request-watch:github.com/x/y#1"}; OTHER = {"taskId": "shell:1"}


def T(status, ask=False, tasks=(), prs=()):
    return {"threadId": "t", "status": status, "waitingForInput": ask, "pendingBackgroundTasks": list(tasks),
            "pullRequests": [{"repository": REPO, "number": n} for n in prs]}


def issue(n, state="OPEN"):
    return dict(number=n, title="x", state=state, url="u", author={"login": "z"}, assignees=[], labels=[], updatedAt="d", body="b")


class Tests(unittest.TestCase):
    def setUp(self):
        self.root = tempfile.TemporaryDirectory()
        self.addCleanup(self.root.cleanup)
        self.old_config = a.CONFIG
        self.addCleanup(setattr, a, "CONFIG", self.old_config)
        (Path(self.root.name) / "work" / "homie").mkdir(parents=True)
        a.CONFIG = str(write_config(Path(self.root.name) / "config.json", self.root.name))

    def test_slots(self):
        for t, e in [(T("waiting", tasks=[PR]), 0), (T("waiting", True, [PR]), 1), (T("waiting", tasks=[PR, OTHER]), 1),
                     (T("waiting"), 1), ({"status": "waiting", "pendingBackgroundTasks": [PR]}, 1),
                     (T("running", tasks=[PR]), 1), (T("queued"), 1), (T("completed"), 0)]:
            self.assertEqual(a.belegt_slot(t), bool(e), t)

    def test_phase(self):
        ok, run, bad = {"ci": "passed"}, {"ci": "running"}, {"ci": "failed"}
        for args, e in [((True, True, T("running"), []), ("done", None)), ((False, False, None, []), ("open", None)),
                        ((False, True, None, []), ("unknown", None)), ((False, True, T("waiting", True), [bad]), ("needs_you", "question")),
                        ((False, True, T("running"), [bad]), ("working", None)), ((False, True, T("waiting"), [ok, bad]), ("needs_you", "ci_failed")),
                        ((False, True, T("waiting"), [ok, run]), ("pr_open", "ci_running")), ((False, True, T("completed"), [ok]), ("pr_open", "ready")),
                        ((False, True, T("completed"), []), ("needs_you", "no_open_pr")), ((False, True, T("neu"), []), ("needs_you", "no_open_pr"))]:
            self.assertEqual(a.phase(*args), e, args)

    def test_ci(self):
        d = lambda c: {"status": "COMPLETED", "conclusion": c}
        for checks, e in [([], "none"), ([d("SUCCESS"), d("SKIPPED")], "passed"), ([d("SUCCESS"), {"status": "IN_PROGRESS", "conclusion": ""}], "running"),
                          ([{"state": "PENDING"}], "running"), ([{"state": "SUCCESS"}], "passed"), ([{"status": "QUEUED"}, d("FAILURE")], "failed")]:
            self.assertEqual(a.ci_stand(checks), e, checks)

    def setup_io(self, threads, state=None):
        a.load = lambda: {"homie#1": "t"} if state is None else state
        a.issues = lambda repo, st, n: [issue(1), issue(2)] if st == "open" else [issue(2, "CLOSED"), issue(3, "CLOSED")]
        a.offene_prs = lambda repo: {}
        a.projekt_threads = threads

    def test_overview(self):
        self.setup_io(lambda n: {"t": T("waiting", tasks=[PR], prs=[9])})  # PR 9 ist auf GitHub nicht mehr offen
        o = a.uebersicht_json("homie")
        self.assertEqual([(t["number"], t["phase"]) for t in o["tickets"]], [(3, "done"), (2, "open"), (1, "needs_you")])
        self.assertEqual(o["slots"]["used"], 0)
        self.assertEqual(o["slots"]["max"], 3)
        self.assertEqual(o["models"][-1], {"id": "deepseek", "model": "tinfoil/deepseek-v4-1-flash", "default": True})

    def test_canonical_state_key_is_read(self):
        self.setup_io(lambda n: {"t": T("running")}, state={f"{KEY}1": "t"})
        o = a.uebersicht_json("homie")
        ticket = next(t for t in o["tickets"] if t["number"] == 1)
        self.assertEqual(ticket["phase"], "working")
        self.assertEqual(ticket["thread"]["id"], "t")
        self.assertEqual(o["slots"]["occupiedBy"], [{"ticket": f"{KEY}1", "status": "running"}])

    def test_t3_down(self):
        self.setup_io(lambda n: a.die("T3 aus"))
        o = a.uebersicht_json("homie")
        self.assertFalse(o["t3Available"]); self.assertIsNone(o["slots"]["used"])
        self.assertEqual([t["phase"] for t in o["tickets"]], ["done", "open", "unknown"])

    def test_errors(self):
        self.setup_io(lambda n: {})
        a.issues = lambda *x: a.die("offline")
        for args, code in [(("homie",), "github_unavailable"), (("fremd",), "bad_request")]:
            with self.assertRaises(a.Fehler) as c: a.uebersicht_json(*args)
            self.assertEqual(c.exception.code, code)
        with self.assertRaises(a.Fehler) as c: a.stand_json("homie", "1;ls")
        self.assertEqual(c.exception.code, "bad_request")

    def test_config_validation_and_example(self):
        old = a.CONFIG
        self.addCleanup(setattr, a, "CONFIG", old)
        a.CONFIG = str(HERE / "t3auftrag.example.json")
        cfg = a.load_config()
        self.assertEqual(cfg["maxActive"], 3)
        self.assertEqual(cfg["projects"]["homie"][1], "0x21sh/homie")
        self.assertEqual(cfg["models"]["opus"], ("claudeAgent", "claude-opus-5-6"))
        self.assertEqual(cfg["defaultModel"], "deepseek")
        self.assertEqual(cfg["prompt"], PROMPT)
        bad_cases = [
            {"maxActive": 0},
            {"models": {}},
            {"models": {"bad alias": {"provider": "p", "model": "m"}}},
            {"defaultModel": "missing"},
            {"projects": {}},
            {"projects": {"homie": {"path": "", "repo": REPO}}},
            {"projects": {"homie": {"path": "/tmp/x", "repo": "not a repo"}}},
            {"prompt": "Hallo {unknown}"},
            {"prompt": "Hallo {"},
            {"recommendation": {"complex": "missing"}},
        ]
        for index, change in enumerate(bad_cases):
            with self.subTest(change=change):
                path = write_config(Path(self.root.name) / "bad.json", self.root.name)
                data = json.loads(path.read_text())
                data.update(change)
                path.write_text(json.dumps(data))
                a.CONFIG = str(path)
                with self.assertRaises(a.Fehler) as caught:
                    a.load_config()
                self.assertEqual(caught.exception.code, "helper_failed")


# --- Schreibbefehle: echter Ablauf in eigenen Prozessen, mit Platzhaltern für t3, gh und git ---

RUNNER = """import importlib.machinery, importlib.util, sys
sys.dont_write_bytecode = True
path, gh, git = sys.argv[1:4]
l = importlib.machinery.SourceFileLoader("t3auftrag", path)
a = importlib.util.module_from_spec(importlib.util.spec_from_loader("t3auftrag", l)); l.exec_module(a)
a.GH, a.GIT = gh, git
sys.argv = ["t3auftrag", *sys.argv[4:]]
a.LOCK_TIMEOUT = float(__import__("os").environ.get("LOCK", 15)); a.CMD_TIMEOUT = float(__import__("os").environ.get("CMD", 30))
a.main()
"""
STUB = """#!{python}
import json, os, sys, time, uuid
from pathlib import Path
root, args, name = Path({root!r}), sys.argv[1:], Path(sys.argv[0]).name
data = sys.stdin.read() if args[-1:] == ["-"] else None
with open(root / "calls", "a") as f:
    f.write(json.dumps([name, args, data]) + "\\n")
if (root / "hang").exists() and (root / "hang").read_text() in " ".join([name, *args]):
    time.sleep(20)
fail = (root / "fail").read_text() if (root / "fail").exists() else None
if fail and fail in " ".join([name, *args]):
    sys.exit("gh: Not Found (HTTP 404)" if fail == "api -X" else "kaputt")
threads = {{p.name: json.loads(p.read_text()) for p in (root / "threads").iterdir()}}
if name == "gh":
    if args[:2] == ["api", "user"]:
        print("me")
    elif args[0] == "api" and args[1] != "-X":
        print(json.dumps({{"pull_request": {{"url": "u"}}}} if (root / "pr").exists() else {{}}))
    elif args[0] == "api":
        print(json.dumps({{"assignees": [{{"login": "me"}}] if args[2] == "POST" else []}}))
    else:
        issue = {{"title": "Titel", "state": "OPEN", "url": "https://github.com/0x21sh/homie/issues/5"}}
        if (root / "issue").exists():
            issue.update(json.loads((root / "issue").read_text()))
        print(json.dumps(issue))
elif name == "t3" and args[1] == "list":
    print(json.dumps(list(threads.values())))
elif name == "t3" and args[1] == "show":
    if args[2] not in threads:
        sys.exit(f"Thread {{args[2]}} is no longer available. Thread ids belong to one environment")
    print(json.dumps({{"thread": threads[args[2]], "messages": []}}))
elif name == "git" and args[0] == "branch":
    if (root / "branches").exists() and args[2] in (root / "branches").read_text().split():
        print("+ " + args[2])
elif name == "t3" and args[1] == "start":
    time.sleep(0.3)
    tid = "neu-" + uuid.uuid4().hex
    thread = {{"threadId": tid, "status": "running", "branch": args[args.index("--branch") + 1]}}
    (root / "threads" / tid).write_text(json.dumps(thread))
    print(json.dumps({{"threadId": tid}}))
"""


class Schreiben(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory(); self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)
        (self.root / "threads").mkdir()
        (self.root / "work" / "homie").mkdir(parents=True)
        (self.root / ".local/bin").mkdir(parents=True)
        for stub in (".local/bin/t3", "gh", "git"):
            f = self.root / stub
            f.write_text(STUB.format(python=sys.executable, root=str(self.root))); f.chmod(0o700)
        self.state = self.root / ".local/state/t3auftrag.json"
        self.config = write_config(self.root / "config.json", self.root)

    def start_process(self, *args):
        return subprocess.Popen(
            [sys.executable, "-c", RUNNER, PATH, str(self.root / "gh"), str(self.root / "git"), *args],
            stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True,
            env=dict(os.environ, HOME=str(self.root), SSH_ORIGINAL_COMMAND="", T3AUFTRAG_CONFIG=str(self.config)))

    def run_cmd(self, *args, stdin=""):
        p = self.start_process(*args)
        out, err = p.communicate(stdin, timeout=30)
        return p.returncode, out, err

    def json_cmd(self, *args, stdin=""):
        rc, out, err = self.run_cmd(*args, "--json", stdin=stdin)
        body = json.loads(out)
        self.assertEqual(body["version"], 1, err)
        self.assertEqual(rc, 1 if "error" in body else 0, out)
        return body

    def code(self, *args, stdin=""):
        return self.json_cmd(*args, stdin=stdin)["error"]["code"]

    def calls(self, prefix):
        f = self.root / "calls"
        lines = [json.loads(l) for l in f.read_text().splitlines()] if f.exists() else []
        return [c for c in lines if " ".join([c[0], *c[1]]).startswith(prefix)]

    def thread(self, tid, branch, status="completed"):
        (self.root / "threads" / tid).write_text(json.dumps({"threadId": tid, "status": status, "branch": branch}))

    def mapping(self, data=None):
        if data is None:
            return json.loads(self.state.read_text()) if self.state.exists() else {}
        self.state.parent.mkdir(parents=True, exist_ok=True); self.state.write_text(json.dumps(data))

    def test_concurrent_starts_give_one_thread(self):
        procs = [self.start_process("umsetzen", "homie", "5", "opus", "--json") for _ in range(6)]
        bodies = [json.loads(p.communicate("", timeout=60)[0]) for p in procs]
        ok = [b for b in bodies if "error" not in b]
        self.assertEqual(len(ok), 1, bodies)
        self.assertEqual([b["error"]["code"] for b in bodies if "error" in b], ["already_started"] * 5)
        self.assertEqual(len(self.calls("t3 thread start")), 1)
        self.assertEqual(self.mapping(), {f"{KEY}5": ok[0]["thread"]["id"]})
        self.assertEqual((ok[0]["number"], ok[0]["model"]), (5, "opus"))

    def test_thread_with_issue_branch_blocks_and_is_adopted(self):
        self.thread("alt", "t3/issue-5")
        self.thread("anderer", "t3/issue-50")
        (self.root / "branches").write_text("t3/issue-5")
        self.assertEqual(self.code("umsetzen", "homie", "5", "opus"), "already_started")
        self.assertEqual(self.mapping(), {f"{KEY}5": "alt"})
        self.assertEqual(self.calls("t3 thread start"), [])

    def test_start_fails_closed_without_branch_check(self):
        self.thread("x", "main")
        (self.root / "branches").write_text("t3/issue-5")
        for fail in ("thread list", "thread show", "git branch"):
            (self.root / "fail").write_text(fail)
            self.assertEqual(self.code("umsetzen", "homie", "5", "opus"), "t3_unavailable")
        self.assertEqual(self.calls("t3 thread start"), [])

    def test_start_does_not_ask_unrelated_threads(self):
        for n in range(5): self.thread(f"x{n}", f"t3/issue-{n + 50}")
        self.assertIn("thread", self.json_cmd("umsetzen", "homie", "5", "opus"))
        self.assertEqual(self.calls("t3 thread show"), [])

    def test_branch_without_visible_thread_blocks(self):
        (self.root / "branches").write_text("t3/issue-5")
        self.assertEqual(self.code("umsetzen", "homie", "5", "opus"), "already_started")
        self.assertEqual((self.calls("t3 thread start"), self.mapping()), ([], {}))

    def test_fresh_thread_without_branch_is_found_by_title(self):
        for tid, title in (("neu", "#5 Titel"), ("anderer", "#50 Titel")):
            (self.root / "threads" / tid).write_text(json.dumps({"threadId": tid, "status": "preparing", "title": title}))
        self.assertEqual(self.code("umsetzen", "homie", "5", "opus"), "already_started")
        self.assertEqual(self.mapping(), {f"{KEY}5": "neu"})

    def test_deleted_thread_does_not_block_starts(self):
        self.mapping({"homie#1": "weg"})
        self.assertIn("thread", self.json_cmd("umsetzen", "homie", "5", "opus"))
        (self.root / "fail").write_text("thread show")
        self.assertEqual(self.code("umsetzen", "homie", "6", "opus"), "t3_unavailable")

    def test_hanging_command_and_busy_lock_end(self):
        (self.root / "hang").write_text("git fetch")
        os.environ.update(LOCK="0.5", CMD="2"); self.addCleanup(lambda: [os.environ.pop(k) for k in ("LOCK", "CMD")])
        first = self.start_process("umsetzen", "homie", "5", "opus", "--json")
        import time
        while not self.calls("git fetch"): time.sleep(0.05)
        self.assertEqual(self.code("umsetzen", "homie", "6", "opus"), "helper_failed")
        self.assertEqual(json.loads(first.communicate("", timeout=10)[0])["error"]["code"], "github_unavailable")
        self.assertEqual(self.mapping(), {})

    def test_slots_full(self):
        for n in (1, 2, 3):
            self.thread(f"t{n}", f"t3/issue-{n}", "running")
        self.mapping({f"homie#{n}": f"t{n}" for n in (1, 2, 3)})
        self.assertEqual(self.code("umsetzen", "homie", "5", "opus"), "slots_full")
        rc, _, err = self.run_cmd("umsetzen", "homie", "5", "opus")
        self.assertEqual((rc, err), (1, "FEHLER: schon 3 Aufträge aktiv: homie#1, homie#2, homie#3\n"))
        self.assertEqual(self.calls("t3 thread start"), [])

    def test_slot_limit_comes_from_config(self):
        self.config = write_config(self.config, self.root, maxActive=1)
        self.thread("t1", "t3/issue-1", "running")
        self.mapping({f"{KEY}1": "t1"})
        self.assertEqual(self.code("umsetzen", "homie", "5", "opus"), "slots_full")
        self.assertEqual(self.calls("t3 thread start"), [])

    def test_start_error_codes(self):
        for args, code in [(("fremd", "5", "opus"), "bad_request"), (("homie", "5;id", "opus"), "bad_request"),
                           (("homie", "5", "gpt"), "bad_request"), (("homie", "5"), "bad_request")]:
            self.assertEqual(self.code("umsetzen", *args), code, args)
        self.assertEqual(self.calls(""), [])
        for fail, code in [("issue view", "github_unavailable"), ("git fetch", "github_unavailable"),
                           ("thread start", "t3_unavailable")]:
            (self.root / "fail").write_text(fail)
            self.assertEqual(self.code("umsetzen", "homie", "5", "opus"), code, fail)
        self.assertEqual(self.mapping(), {})

    def test_start_refuses_closed_issues_and_pull_requests(self):
        pull = "https://github.com/0x21sh/homie/pull/5"
        for issue, text in [({"state": "CLOSED"}, "geschlossen"), ({"url": pull}, "Pull Request"),
                            ({"url": pull, "state": "MERGED"}, "Pull Request")]:
            (self.root / "issue").write_text(json.dumps(issue))
            error = self.json_cmd("umsetzen", "homie", "5", "opus")["error"]
            self.assertEqual(error["code"], "bad_request"); self.assertIn(text, error["message"])
            rc, out, err = self.run_cmd("umsetzen", "homie", "5", "opus")
            self.assertEqual((rc, out), (1, "")); self.assertIn(text, err)
        self.assertEqual(self.calls("t3 thread start"), [])
        self.assertEqual(self.mapping(), {})

    def test_start_text_output_unchanged(self):
        rc, out, _ = self.run_cmd("umsetzen", "homie", "5", "OPUS")
        tid = self.mapping()[f"{KEY}5"]
        self.assertEqual((rc, out), (0, f"Gestartet: homie#5, Thread {tid}, Modell claude-opus-5-6\n"))
        rc, out, err = self.run_cmd("umsetzen", "homie", "5", "opus")
        self.assertEqual((rc, out, err), (1, "", f"FEHLER: homie#5 hat schon einen Thread: {tid}\n"))

    def test_start_uses_configured_prompt_and_model(self):
        self.config = write_config(self.config, self.root, prompt="Issue {project}/{nr} in {repo}: {title}")
        rc, out, err = self.run_cmd("umsetzen", "homie", "5", "deepseek")
        self.assertEqual(rc, 0, err)
        start = self.calls("t3 thread start")[0][1]
        self.assertEqual(start[-1], f"Issue homie/5 in {REPO}: Titel")
        self.assertEqual(start[start.index("--provider") + 1], "opencode")
        self.assertEqual(start[start.index("--model") + 1], "tinfoil/deepseek-v4-1-flash")
        self.assertGreater(len(start), 0)

    def test_reply_text_only_via_stdin(self):
        self.mapping({"homie#5": "t"})
        text = "--json; $(id) \"ü\"\nzweite Zeile"
        self.assertEqual(self.json_cmd("antwort", "homie", "5", stdin=text)["thread"], {"id": "t"})
        self.assertEqual(self.calls("t3")[0][1:], [["thread", "send", "t", "-"], text])
        self.assertEqual(self.run_cmd("antwort", "homie", "5", stdin=text)[:2], (0, "Gesendet.\n"))
        # Als Argument wird Text nicht angenommen.
        self.assertEqual(self.run_cmd("antwort", "homie", "5", "Hallo")[0], 1)
        self.assertEqual(len(self.calls("t3")), 2)

    def test_reply_accepts_canonical_key(self):
        self.mapping({f"{KEY}5": "t"})
        self.assertEqual(self.json_cmd("antwort", "homie", "5", stdin="x")["thread"], {"id": "t"})

    def test_reply_error_codes(self):
        self.assertEqual(self.code("antwort", "homie", "5", stdin="x"), "not_started")
        self.mapping({"homie#5": "t"})
        self.assertEqual(self.code("antwort", "homie", "5", stdin="  "), "bad_request")
        (self.root / "fail").write_text("thread send")
        self.assertEqual(self.code("antwort", "homie", "5", stdin="x"), "t3_unavailable")

    def test_assign_and_unassign(self):
        self.assertEqual(self.json_cmd("zuweisen", "homie", "5")["assignees"], ["me"])
        self.assertEqual(self.json_cmd("freigeben", "homie", "5")["assignees"], [])
        repo = REPO
        self.assertEqual([c[1] for c in self.calls("gh api -X")],
                         [["api", "-X", m, f"repos/{repo}/issues/5/assignees", "-f", "assignees[]=me"]
                          for m in ("POST", "DELETE")])
        self.assertEqual(self.run_cmd("zuweisen", "homie", "5")[:2], (0, "Zugewiesen: homie#5\n"))
        self.assertEqual(self.run_cmd("freigeben", "homie", "5")[:2], (0, "Freigegeben: homie#5\n"))
        self.assertEqual(self.calls("t3"), [])
        self.assertEqual(self.code("zuweisen", "homie", "x"), "bad_request")
        (self.root / "pr").touch()
        for cmd in ("zuweisen", "freigeben"): self.assertEqual(self.code(cmd, "homie", "5"), "bad_request")
        self.assertEqual(len(self.calls("gh api -X")), 4)
        (self.root / "pr").unlink()
        for fail, code in [("api user", "github_unavailable"), ("api -X", "not_found")]:
            (self.root / "fail").write_text(fail)
            self.assertEqual(self.code("zuweisen", "homie", "5"), code)

    def test_missing_and_invalid_config_fail_cleanly(self):
        self.config.unlink()
        self.assertEqual(self.code("umsetzen", "homie", "5", "opus"), "helper_failed")
        rc, out, err = self.run_cmd("umsetzen", "homie", "5", "opus")
        self.assertEqual((rc, out), (1, ""))
        self.assertTrue(err.startswith("FEHLER: Konfiguration:"), err)
        self.assertEqual(self.calls(""), [])
        for change in ({"maxActive": 0}, {"models": {}}, {"projects": {}},
                       {"prompt": "x {bad}"}, {"recommendation": {"default": "missing"}}):
            data = config_data(self.root)
            data.update(change)
            self.config.write_text(json.dumps(data))
            self.assertEqual(self.code("umsetzen", "homie", "5", "opus"), "helper_failed", change)
        self.assertEqual(self.calls(""), [])

    def test_unknown_project_never_reaches_external_tools(self):
        self.assertEqual(self.code("umsetzen", "fremd", "5", "opus"), "bad_request")
        self.assertEqual(self.code("antwort", "fremd", "5", stdin="x"), "bad_request")
        self.assertEqual(self.code("stand", "fremd", "5"), "bad_request")
        self.assertEqual(self.calls(""), [])


if __name__ == "__main__":
    unittest.main()
