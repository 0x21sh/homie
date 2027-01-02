#!/usr/bin/env python3
"""First-time setup for homie-tickets: one computer (local) or two (ssh).

Run after installing the plugin:

    python3 ~/.hermes/plugins/homie-tickets/setup.py local
    python3 ~/.hermes/plugins/homie-tickets/setup.py ssh <user>@<host>

The script only writes the plugin settings, creates the SSH key and pins the T3 host key.
It never edits authorized_keys on the T3 machine and never restarts Hermes for you.
"""
from __future__ import annotations

import argparse
import os
import re
import shutil
import stat
import subprocess
import sys
from pathlib import Path

SETTINGS = "plugins.entries.homie-tickets.settings"
PLUGIN = "homie-tickets"
HOST = re.compile(r"[A-Za-z0-9_][A-Za-z0-9_.:-]*")
USER = re.compile(r"[A-Za-z0-9_][A-Za-z0-9_.-]*")


class SetupError(Exception):
    pass


def _run(command: list[str], *, check: bool = True, input_text: str | None = None) -> subprocess.CompletedProcess:
    try:
        result = subprocess.run(
            command,
            input=input_text,
            capture_output=True,
            text=True,
            check=False,
        )
    except OSError as exc:
        raise SetupError(f"cannot run {command[0]}: {exc}") from None
    if check and result.returncode != 0:
        detail = (result.stderr or result.stdout).strip()
        raise SetupError(f"{command[0]} failed: {detail or 'exit code ' + str(result.returncode)}")
    return result


def _hermes_binary() -> str:
    binary = os.environ.get("HOMIE_SETUP_HERMES") or shutil.which("hermes")
    if not binary:
        raise SetupError("Hermes CLI 'hermes' was not found on PATH")
    return binary


def _config_set(key: str, value: str) -> None:
    _run([_hermes_binary(), "config", "set", f"{SETTINGS}.{key}", value])


def _enable_plugin() -> None:
    _run([_hermes_binary(), "plugins", "enable", PLUGIN])


def _helper_path(explicit: str | None) -> Path:
    candidates = []
    if explicit:
        candidates.append(Path(explicit))
    found = shutil.which("t3auftrag")
    if found:
        candidates.append(Path(found))
    candidates.append(Path(os.environ.get("HOME", "~")).expanduser() / ".local" / "bin" / "t3auftrag")
    for path in candidates:
        expanded = path.expanduser()
        if expanded.is_file():
            return expanded.resolve()
    raise SetupError(
        "helper 't3auftrag' was not found; install scripts/homie-tickets/t3auftrag.py as "
        "~/.local/bin/t3auftrag or pass --helper-path"
    )


def setup_local(helper: str | None, *, assume_yes: bool = False) -> list[str]:
    path = _helper_path(helper)
    if not (path.stat().st_mode & stat.S_IXUSR):
        os.chmod(path, path.stat().st_mode | stat.S_IXUSR)
    _enable_plugin()
    _config_set("mode", "local")
    _config_set("helper_path", str(path))
    lines = [
        "Configured homie-tickets for one computer (mode: local).",
        f"Helper: {path}",
        "",
        "WARNING: with mode local, Hermes and T3 run as the same user.",
        "The allow list only protects against mistakes and dashboard calls, not against a bot with a terminal:",
        "such a bot can run 't3auftrag allow' itself or call T3 directly. For a hard boundary, run Hermes as a",
        "separate user and use two computers (mode: ssh).",
        "",
        "Next step: restart the process Homie talks to, then open Tickets in Homie.",
        "  Gateway:   hermes gateway restart",
        "  Dashboard: restart the service or terminal that runs 'hermes dashboard'",
    ]
    if not assume_yes:
        lines.insert(2, "Continue only if one computer and one user is what you want.")
    return lines


def _key_paths(key_file: str | None) -> tuple[Path, Path]:
    base = Path(key_file).expanduser() if key_file else Path(os.environ.get("HOME", "~")).expanduser() / ".ssh" / "homie-tickets"
    return base, Path(str(base) + ".pub")


def _ensure_key(private: Path, public: Path) -> str:
    if not private.is_file():
        private.parent.mkdir(parents=True, exist_ok=True, mode=0o700)
        _run(["ssh-keygen", "-t", "ed25519", "-N", "", "-C", PLUGIN, "-f", str(private)])
    if not public.is_file():
        result = _run(["ssh-keygen", "-y", "-f", str(private)])
        public.write_text(result.stdout, encoding="utf-8")
    return public.read_text(encoding="utf-8").strip()


def _authorized_keys_line(public_key: str, remote_helper: str) -> str:
    parts = public_key.split()
    if len(parts) < 2:
        raise SetupError("public key is invalid")
    key_type, key_data = parts[0], parts[1]
    if '"' in remote_helper or "\n" in remote_helper:
        raise SetupError("remote helper path contains an invalid character")
    return f'restrict,command="{remote_helper}" {key_type} {key_data} {PLUGIN}'


def setup_ssh(
    target: str,
    *,
    port: int = 22,
    key_file: str | None = None,
    known_hosts_file: str | None = None,
    remote_helper: str | None = None,
    skip_host_key: bool = False,
) -> list[str]:
    if "@" not in target:
        raise SetupError("target must be <user>@<host>")
    user, host = target.split("@", 1)
    if not USER.fullmatch(user):
        raise SetupError("SSH user is missing or invalid")
    if not HOST.fullmatch(host):
        raise SetupError("SSH host is missing or invalid")
    if port < 1 or port > 65535:
        raise SetupError("port must be between 1 and 65535")
    private, public = _key_paths(key_file)
    public_key = _ensure_key(private, public)
    known_hosts = (
        Path(known_hosts_file).expanduser()
        if known_hosts_file
        else Path(os.environ.get("HOME", "~")).expanduser() / ".ssh" / "homie-tickets_known_hosts"
    )
    fingerprint = ""
    if skip_host_key:
        lines_note = "Host key pinning was skipped; pin ~/.ssh/homie-tickets_known_hosts manually."
    else:
        known_hosts.parent.mkdir(parents=True, exist_ok=True, mode=0o700)
        scanned = _run(["ssh-keyscan", "-T", "5", "-p", str(port), "-t", "ed25519", host])
        host_keys = [line for line in scanned.stdout.splitlines() if line.strip() and not line.startswith("#")]
        if not host_keys:
            raise SetupError("ssh-keyscan returned no host key")
        tmp = Path(str(known_hosts) + ".tmp")
        tmp.write_text("\n".join(host_keys) + "\n", encoding="utf-8")
        os.chmod(tmp, 0o600)
        os.replace(tmp, known_hosts)
        fingerprint = _run(["ssh-keygen", "-lf", str(known_hosts)]).stdout.strip()
        lines_note = f"Pinned host key in {known_hosts}"
    helper = remote_helper or f"/home/{user}/.local/bin/t3auftrag"
    line = _authorized_keys_line(public_key, helper)
    _enable_plugin()
    _config_set("mode", "ssh")
    _config_set("host", host)
    _config_set("user", user)
    _config_set("key_file", str(private))
    _config_set("known_hosts_file", str(known_hosts))
    if port != 22:
        _config_set("port", str(port))
    lines = [
        "Configured homie-tickets for two computers (mode: ssh).",
        f"Gateway key: {private}",
        lines_note,
    ]
    if fingerprint:
        lines.append(f"T3 host key fingerprint: {fingerprint}")
    lines += [
        "",
        "On the T3 machine, add this single line to ~/.ssh/authorized_keys:",
        "",
        line,
        "",
        "Then compare the fingerprint with the T3 machine:",
        "  ssh-keygen -lf /etc/ssh/ssh_host_ed25519_key.pub",
        "Continue only if both fingerprints match.",
        "",
        "Next steps:",
        "1. Install the helper on the T3 machine and edit ~/.config/t3auftrag/config.json.",
        "2. Restart the process Homie talks to:",
        "   Gateway:   hermes gateway restart",
        "   Dashboard: restart the service or terminal that runs 'hermes dashboard'",
        "3. Open Tickets in Homie; the checklist shows the running plugin and helper versions.",
    ]
    return lines


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = parser.add_subparsers(dest="mode", required=True)
    local = sub.add_parser("local", help="one computer: Hermes and T3 run as the same user")
    local.add_argument("--helper-path", help="path to the t3auftrag helper (default: on PATH or ~/.local/bin)")
    ssh = sub.add_parser("ssh", help="two computers: helper on the T3 machine over SSH")
    ssh.add_argument("target", help="SSH user and host of the T3 machine, e.g. t3@example.lan")
    ssh.add_argument("--port", type=int, default=22, help="SSH port (default: 22)")
    ssh.add_argument("--key-file", help="private key path (default: ~/.ssh/homie-tickets)")
    ssh.add_argument("--known-hosts-file", help="known hosts file (default: ~/.ssh/homie-tickets_known_hosts)")
    ssh.add_argument("--remote-helper-path", help="t3auftrag path on the T3 machine")
    ssh.add_argument("--skip-host-key", action="store_true", help="do not run ssh-keyscan (testing/offline)")
    return parser


def main(argv: list[str] | None = None) -> int:
    args = build_parser().parse_args(argv)
    try:
        if args.mode == "local":
            lines = setup_local(args.helper_path)
        else:
            lines = setup_ssh(
                args.target,
                port=args.port,
                key_file=args.key_file,
                known_hosts_file=args.known_hosts_file,
                remote_helper=args.remote_helper_path,
                skip_host_key=args.skip_host_key,
            )
    except SetupError as exc:
        print(f"ERROR: {exc}", file=sys.stderr)
        return 1
    print("\n".join(lines))
    return 0


if __name__ == "__main__":
    sys.exit(main())
