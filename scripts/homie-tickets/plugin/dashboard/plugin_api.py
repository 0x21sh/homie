"""Read-only ticket routes, mounted by Hermes at /api/plugins/homie-tickets/.

Each request runs one fixed t3auftrag command on the development server over SSH and passes its
JSON on. Authentication is the dashboard's own: Hermes rejects callers without it before a route runs.
Interface (version 1): issue #187 of 0x21sh/homie.
"""

from __future__ import annotations

import json
import logging
import os
import re
import subprocess
import threading
import time
from concurrent.futures import Future

from fastapi import APIRouter
from fastapi.responses import JSONResponse

log = logging.getLogger(__name__)
router = APIRouter()

SSH = "ssh"
PROJECTS = frozenset({"homie"})
NUMBER = re.compile(r"[1-9][0-9]{0,8}")
# Neither may start with "-", or ssh would read it as an option.
HOST = re.compile(r"[A-Za-z0-9_][A-Za-z0-9_.:-]*")
USER = re.compile(r"[A-Za-z0-9_][A-Za-z0-9_.-]*")
STATUS = {
    "bad_request": 400,
    "not_found": 404,
    "github_unavailable": 502,
    "helper_failed": 502,
    "dev_unreachable": 503,
    "timeout": 504,
}
Answer = tuple[int, dict]


def _error(code: str, message: str) -> Answer:
    return STATUS[code], {"version": 1, "error": {"code": code, "message": message}}


def _settings() -> dict:
    """``plugins.entries.homie-tickets.settings`` from config.yaml."""
    from hermes_cli.config import load_config_readonly

    node = load_config_readonly()
    for key in ("plugins", "entries", "homie-tickets", "settings"):
        node = node.get(key) if isinstance(node, dict) else None
    return node if isinstance(node, dict) else {}


def _number_setting(settings: dict, key: str, default: int, low: int, high: int) -> int:
    value = settings.get(key, default)
    if type(value) is not int or not low <= value <= high:
        raise ValueError(f"{key} must be a number from {low} to {high}")
    return value


def _ssh_command(settings: dict) -> list[str]:
    host, user, key_file = (str(settings.get(k) or "") for k in ("host", "user", "key_file"))
    if not HOST.fullmatch(host):
        raise ValueError("host is missing or invalid")
    if not USER.fullmatch(user):
        raise ValueError("user is missing or invalid")
    key_file = os.path.expanduser(key_file)
    if not os.path.isfile(key_file):
        raise ValueError("key_file is missing or not a file")
    options = [
        "BatchMode=yes",
        "StrictHostKeyChecking=yes",
        "IdentitiesOnly=yes",
        "IdentityAgent=none",
        "ForwardAgent=no",
        "ClearAllForwardings=yes",
        "ConnectTimeout=5",
    ]
    if known_hosts := str(settings.get("known_hosts_file") or ""):
        options.append(f"UserKnownHostsFile={os.path.expanduser(known_hosts)}")
    port = _number_setting(settings, "port", 22, 1, 65535)
    # -F /dev/null: nothing in an ssh_config may loosen these options or reroute the connection.
    command = [SSH, "-F", "/dev/null", "-n", "-T", "-i", key_file, "-p", str(port), "-l", user]
    for option in options:
        command += ["-o", option]
    return [*command, "--", host]


def _run(command: list[str], timeout: int) -> Answer:
    try:
        done = subprocess.run(
            command, stdin=subprocess.DEVNULL, capture_output=True, timeout=timeout, check=False)
    except subprocess.TimeoutExpired:
        return _error("timeout", "The development server did not answer in time")
    except OSError as exc:
        log.warning("homie-tickets: cannot start ssh: %s", exc)
        return _error("helper_failed", "SSH could not be started on the gateway")
    stderr = done.stderr.decode("utf-8", "replace").strip()[-2000:]
    if done.returncode == 255:  # ssh's own failure: network, host key or login
        log.warning("homie-tickets: ssh failed: %s", stderr)
        return _error("dev_unreachable", "The development server cannot be reached")
    try:
        body = json.loads(done.stdout.decode("utf-8"))
    except ValueError:  # includes UnicodeDecodeError
        body = None
    if isinstance(body, dict) and body.get("version") == 1:
        error = body.get("error")
        if done.returncode == 0 and error is None:
            return 200, body
        if isinstance(error, dict) and error.get("code") in STATUS:
            return _error(error["code"], str(error.get("message") or "The helper reported an error"))
    log.warning("homie-tickets: helper failed with exit code %s: %s", done.returncode, stderr)
    return _error("helper_failed", "The helper on the development server failed")


class _Cache:
    """Keeps an answer, error or not, for a few seconds; concurrent callers share one helper run."""

    def __init__(self, clock=time.monotonic) -> None:
        self.clock = clock
        self._lock = threading.Lock()
        self._entries: dict[tuple, tuple[Future, float | None]] = {}  # expiry None: still running

    def get(self, key: tuple, ttl: int, load):
        with self._lock:
            now = self.clock()
            for old in [k for k, (_, expires) in self._entries.items() if expires is not None and expires <= now]:
                del self._entries[old]
            running = self._entries.get(key)
            future = running[0] if running else Future()
            if not running:
                self._entries[key] = future, None
        if running:
            return future.result()
        try:
            answer = load()
        except BaseException as exc:
            with self._lock:
                del self._entries[key]
            future.set_exception(exc)
            raise
        with self._lock:
            self._entries[key] = future, self.clock() + ttl
        future.set_result(answer)
        return answer


_cache = _Cache()


def _helper(*args: str) -> JSONResponse:
    """Run ``t3auftrag <args> --json``. Every argument is a constant or was matched against a fixed pattern."""
    try:
        settings = _settings()
        command = [*_ssh_command(settings), " ".join((*args, "--json"))]
        timeout = _number_setting(settings, "timeout_seconds", 20, 1, 120)
        ttl = _number_setting(settings, "cache_seconds", 10, 0, 300)
    except ValueError as exc:
        status, body = _error("helper_failed", f"homie-tickets is not configured: {exc}")
    else:
        status, body = _cache.get(tuple(command), ttl, lambda: _run(command, timeout))
    return JSONResponse(body, status_code=status, headers={"Cache-Control": "no-store"})


def _reject(message: str) -> JSONResponse:
    status, body = _error("bad_request", message)
    return JSONResponse(body, status_code=status)


# Plain ``def``: FastAPI runs these in its thread pool, so a slow SSH call does not block the server.
@router.get("/overview")
def overview(project: str = ""):
    if project not in PROJECTS:
        return _reject("Unknown project")
    return _helper("uebersicht", project)


@router.get("/tickets/{project}/{nr}")
def ticket(project: str, nr: str):
    if project not in PROJECTS:
        return _reject("Unknown project")
    if not NUMBER.fullmatch(nr):
        return _reject("The ticket number must be a positive number")
    return _helper("stand", project, nr)
