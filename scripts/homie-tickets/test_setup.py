#!/usr/bin/env python3
"""Offline tests for plugin/setup.py with stand-in hermes, ssh-keygen and ssh-keyscan."""
import os
import stat
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

HERE = Path(__file__).resolve().parent
SETUP = HERE / "plugin" / "setup.py"

FAKE_HERMES = """#!/usr/bin/env python3
import json, os, sys
from pathlib import Path
Path(os.environ["CALLS"]).open("a").write(json.dumps(sys.argv[1:]) + "\\n")
"""

FAKE_KEYGEN = """#!/usr/bin/env python3
import sys
from pathlib import Path
args = sys.argv[1:]
if "-lf" in args:
    print("256 SHA256:test t3-host (ED25519)")
    raise SystemExit(0)
if "-y" in args:
    print("ssh-ed25519 AAAAC3NzaC1lZDI1NTE5AAAAITest test")
    raise SystemExit(0)
if "-f" in args:
    path = Path(args[args.index("-f") + 1])
    path.write_text("PRIVATE")
    path.with_name(path.name + ".pub").write_text("ssh-ed25519 AAAAC3NzaC1lZDI1NTE5AAAAITest homie-tickets\\n")
    raise SystemExit(0)
raise SystemExit(2)
"""

FAKE_SCAN = """#!/usr/bin/env python3
import os, sys
from pathlib import Path
Path(os.environ["CALLS"]).open("a").write("ssh-keyscan " + " ".join(sys.argv[1:]) + "\\n")
print("t3.example ssh-ed25519 AAAAC3NzaC1lZDI1NTE5AAAAIHost")
"""


class SetupTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.root = Path(self.tmp.name)
        self.bin = self.root / "bin"
        self.bin.mkdir()
        self.calls = self.root / "calls"
        for name, body in (("hermes", FAKE_HERMES), ("ssh-keygen", FAKE_KEYGEN), ("ssh-keyscan", FAKE_SCAN)):
            path = self.bin / name
            path.write_text(body)
            path.chmod(path.stat().st_mode | stat.S_IXUSR)
        self.helper = self.root / "t3auftrag"
        self.helper.write_text("#!/bin/sh\n")
        self.helper.chmod(self.helper.stat().st_mode | stat.S_IXUSR)

    def run_setup(self, *args):
        env = dict(os.environ)
        env.update({
            "HOME": str(self.root / "home"),
            "PATH": f"{self.bin}:/usr/bin:/bin",
            "HOMIE_SETUP_HERMES": str(self.bin / "hermes"),
            "CALLS": str(self.calls),
        })
        return subprocess.run([sys.executable, str(SETUP), *args], capture_output=True, text=True, env=env)

    def call_lines(self):
        if not self.calls.exists():
            return []
        lines = []
        for line in self.calls.read_text().splitlines():
            lines.append(__import__("json").loads(line) if line.startswith("[") else line)
        return lines

    def test_local_configures_helper_and_warns_about_hard_boundary(self):
        result = self.run_setup("local", "--helper-path", str(self.helper))
        self.assertEqual(result.returncode, 0, result.stderr)
        calls = self.call_lines()
        self.assertIn(["plugins", "enable", "homie-tickets"], calls)
        self.assertIn(["config", "set", "plugins.entries.homie-tickets.settings.mode", "local"], calls)
        self.assertIn(
            ["config", "set", "plugins.entries.homie-tickets.settings.helper_path", str(self.helper.resolve())],
            calls,
        )
        self.assertIn("bot with a terminal", result.stdout)
        self.assertIn("hard boundary", result.stdout)
        self.assertIn("hermes gateway restart", result.stdout)

    def test_local_fails_clearly_without_helper(self):
        result = self.run_setup("local")
        self.assertEqual(result.returncode, 1)
        self.assertIn("t3auftrag", result.stderr)
        self.assertEqual(self.call_lines(), [])

    def test_ssh_creates_key_pins_host_and_prints_authorized_keys_line(self):
        result = self.run_setup(
            "ssh", "t3@t3.example", "--port", "2222",
            "--key-file", str(self.root / "key"),
            "--known-hosts-file", str(self.root / "known"),
        )
        self.assertEqual(result.returncode, 0, result.stderr)
        key = self.root / "key"
        self.assertTrue(key.is_file())
        self.assertTrue((self.root / "known").is_file())
        self.assertIn(
            'restrict,command="/home/t3/.local/bin/t3auftrag" ssh-ed25519 AAAAC3NzaC1lZDI1NTE5AAAAITest homie-tickets',
            result.stdout,
        )
        self.assertIn("T3 host key fingerprint: 256 SHA256:test", result.stdout)
        self.assertIn("ssh-keygen -lf /etc/ssh/ssh_host_ed25519_key.pub", result.stdout)
        calls = self.call_lines()
        self.assertIn(["config", "set", "plugins.entries.homie-tickets.settings.mode", "ssh"], calls)
        self.assertIn(["config", "set", "plugins.entries.homie-tickets.settings.host", "t3.example"], calls)
        self.assertIn(["config", "set", "plugins.entries.homie-tickets.settings.user", "t3"], calls)
        self.assertIn(["config", "set", "plugins.entries.homie-tickets.settings.port", "2222"], calls)
        self.assertTrue(any(c.startswith("ssh-keyscan ") and "-p 2222" in c for c in calls))

    def test_ssh_rejects_unsafe_target_and_keeps_existing_key(self):
        result = self.run_setup("ssh", "bad user@host")
        self.assertEqual(result.returncode, 1)
        self.assertIn("invalid", result.stderr)
        self.assertEqual(self.call_lines(), [])
        key = self.root / "key"
        key.write_text("EXISTING")
        result = self.run_setup(
            "ssh", "t3@t3.example", "--key-file", str(key),
            "--known-hosts-file", str(self.root / "known"), "--skip-host-key",
        )
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(key.read_text(), "EXISTING")
        self.assertIn("Host key pinning was skipped", result.stdout)


if __name__ == "__main__":
    unittest.main()
