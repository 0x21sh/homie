#!/usr/bin/env python3
"""Daily sync report for Homie: Hermes server contract and upstream app commits.

Read-only with respect to code: it reports, it never merges. Stdlib only, no Gradle.
See docs/sync-report.md for setup, rules and the acknowledge protocol.

    sync_report.py run                 print a report, or {"wakeAgent": false} when quiet
    sync_report.py ack ID [--ticket server=t_x] [--ticket upstream=t_y]
    sync_report.py diff OLD NEW        contract diff of two hermes-agent revisions (no state)
    sync_report.py status              show saved state
"""

from __future__ import annotations

import argparse
import datetime as dt
import hashlib
import importlib.util
import json
import os
import re
import subprocess
import sys
import tarfile
import tempfile
import urllib.request
from pathlib import Path

HOME = Path(os.environ.get("HOMIE_SYNC_HOME", Path.home() / "homie-sync"))
SERVER_URL = "https://github.com/NousResearch/hermes-agent.git"
UPSTREAM_URL = "https://github.com/Hy4ri/hermes-mobile.git"
HOMIE_URL = "git@github.com:0x21sh/homie.git"
STATUS_URL = os.environ.get("HOMIE_SYNC_STATUS_URL", "https://ai.0x21.sh/api/status")
RELEASES_URL = "https://api.github.com/repos/NousResearch/hermes-agent/releases?per_page=30"
CONTRACT = "apps/shared/src/gateway-contract.openrpc.json"
ROUTE_PATHS = ["hermes_cli", "plugins", "gateway"]
QUIET = '{"wakeAgent": false}'
MAX_SILENT_FAILURES = 3

# Homie's own contract snapshot (22.12.) and the last upstream commit already handled elsewhere.
START = {
    "server_main": "6875b4abf467bcc9d9cda51573fb33b1f6d741da",
    "server_running": "6875b4abf467bcc9d9cda51573fb33b1f6d741da",
    "upstream": "d211df86b7c27d4574ed4b6fe6cf5efca462727c",
    "release": "2026-12-22T10:52:13Z",
}

# Cut areas win over target areas: "/api/plugins/kanban" is handled before the generic plugin rule.
TARGET = [
    ("Kanban", r"kanban"),
    ("Voice", r"voice|audio|\btts|\bstt|speak|transcri|wake\."),
    ("Gruppen", r"groups?\b|hosted.?room|\brooms?\b"),
    ("Routinen", r"\bcron|routine|schedul"),
    ("Posteingang", r"inbox|approval|clarify|request\.answer|pending"),
    ("Mitteilungen", r"\bpush|notif"),
    ("Skills", r"\bskills?\b"),
    ("Bots", r"\bbots?\b|bot_|profile|agents?\b|personality|avatar"),
    ("Verbindung", r"client\.|connection\b|auth\b|/auth/|ws-ticket|\bping\b|/status$|gateway\.(cap|ready)|login|reconnect|websocket"),
    ("Chat", r"session|prompt|message|chat|subagent|delegation|image|file\.attach|pdf|media|command|slash|complete\.|model\.options|projects?\b|memory|usage|tool\.|reasoning|thinking|composer"),
]
CUT = (
    r"toolsets?|plugins?(?!/kanban)\b|\bmcp|webhook|/channels?|messaging|pairing|config|/env\b|\bkeys?\b|save_key|"
    r"provider|local.?models?|system|\blogs?\b|/files?\b|vault|billing|subscription|free_tier|achievement|"
    r"wrapped|\bpets?\b|widget|tunnel|\bssh\b|profilelock|profile.?lock|presets?|skills.?hub|shared_metrics|"
    r"display\.|browser|onboarding|learning|a2a|connectors?|marketplace"
)
# Release notes are prose, so the name patterns above would match nearly every line.
NOTE_WORDS = re.compile(
    r"\bmobile\b|gateway|voice|group chat|\binbox|kanban|routine|\bcron|scheduled|push notif|\bbots?\b|bot chat|"
    r"reconnect|dropped connection|approval|sign-in|clarify",
    re.I,
)
URGENT = re.compile(
    r"secur|vulnerab|\bcve|credential|\btokens?\b|\btls\b|certificate|\bauth|login|leak|"
    r"connect|websocket|\bws\b|socket|handshake|offline|keepalive|heartbeat",
    re.I,
)
SOURCE_PREFIX = "app/src/main/java/com/m57/hermescontrol/"
CUT_DIRS = re.compile(
    r"^(ui/(achievements|billing|capabilities|channels|config|files|keys|localmodels|logs|mcp|pairing|pet|"
    r"plugins|providers|system|toolsets|webhooks|wrapped|connectors)|data/(pet|tunnel|wrapped)|profilelock|"
    r"theme/presets|widget)/"
)


class SyncError(RuntimeError):
    pass


# --- helpers ---------------------------------------------------------------------------------


def git(repo: Path, *args: str, ok: tuple[int, ...] = (0,)) -> str:
    env = {**os.environ, "GIT_TERMINAL_PROMPT": "0", "GIT_SSH_COMMAND": "ssh -o BatchMode=yes"}
    try:
        res = subprocess.run(
            ["git", "-C", str(repo), *args], capture_output=True, text=True, errors="replace", env=env, timeout=600
        )
    except subprocess.TimeoutExpired as exc:
        raise SyncError(f"git {args[0]}: Zeitlimit") from exc
    if res.returncode not in ok:
        raise SyncError(f"git {' '.join(args[:3])}: {res.stderr.strip()[-400:]}")
    return res.stdout


def fetch_json(url: str):
    req = urllib.request.Request(url, headers={"User-Agent": "homie-sync/1"})
    with urllib.request.urlopen(req, timeout=30) as resp:
        return json.load(resp)


def digest(*parts: str) -> str:
    return hashlib.sha256("\0".join(parts).encode()).hexdigest()[:12]


def topic(text: str) -> str | None:
    """Target area of a name, '' for cut areas, None when unknown."""
    if re.search(CUT, text, re.I) and "kanban" not in text.lower():
        return ""
    for name, pattern in TARGET:
        if re.search(pattern, text, re.I):
            return name
    return None


def archive(repo: Path, rev: str, paths: list[str], dest: Path) -> None:
    present = [p for p in paths if git(repo, "ls-tree", "--name-only", rev, p).strip()]
    if not present:
        return
    tar = dest / "tree.tar"
    git(repo, "archive", "-o", str(tar), rev, "--", *present)
    with tarfile.open(tar) as handle:
        handle.extractall(dest, filter="data")
    tar.unlink()


# --- what Homie uses -------------------------------------------------------------------------


class Homie:
    """Names Homie's production code mentions. Purely lexical, so it errs towards 'used'."""

    def __init__(self, texts: dict[str, str]):
        self.files = set(texts)
        code = "\n".join(t for f, t in texts.items() if f.endswith(".kt"))
        code = re.sub(r"^\s*(//|\*|/\*).*$", "", code, flags=re.M)
        self.strings = set(re.findall(r'"([^"\n]{1,200})"', code))
        self.words = set(re.findall(r"[A-Za-z_][A-Za-z0-9_]*", code))
        self.routes: set[tuple[str, str]] = set()
        for verb, path in re.findall(r'@(GET|POST|PUT|PATCH|DELETE)\(\s*(?:value\s*=\s*)?"([^"]+)"', code):
            self.routes.add((verb, norm_path(path)))
        for verb, path in re.findall(r'@HTTP\(\s*method\s*=\s*"(\w+)",\s*path\s*=\s*"([^"]+)"', code):
            self.routes.add((verb, norm_path(path)))
        self.raw_paths = {norm_path(s) for s in self.strings if re.match(r"/?(api|auth)/", s)}
        self.nullable: dict[str, set[bool]] = {}
        decl = r'(?:@SerialName\(\s*"(\w+)"\s*\)\s*)?(?:va[lr])\s+(\w+)\s*:\s*([^=,\n)]+)'
        for serial, name, kind in re.findall(decl, code):
            self.nullable.setdefault(serial or name, set()).add(kind.strip().endswith("?"))

    @classmethod
    def load(cls, repo: Path, rev: str) -> "Homie":
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            archive(repo, rev, ["app/src/main", "app/src/foss"], root)
            texts = {}
            for path in root.rglob("*"):
                if path.is_file():
                    rel = path.relative_to(root).as_posix()
                    texts[rel] = path.read_text("utf-8", "replace") if path.suffix == ".kt" else ""
        if len(texts) < 100:
            raise SyncError(f"Homie-Quellen in {rev} unvollständig ({len(texts)} Dateien)")
        homie = cls(texts)
        homie.files |= set(git(repo, "ls-tree", "-r", "--name-only", rev).splitlines())
        return homie

    def uses_name(self, name: str) -> bool:
        return name in self.strings

    def uses_field(self, field: str) -> bool:
        parts = field.split("_")
        camel = parts[0] + "".join(p[:1].upper() + p[1:] for p in parts[1:])
        return field in self.words or field in self.strings or camel in self.words

    def requires_field(self, field: str) -> bool:
        parts = field.split("_")
        camel = parts[0] + "".join(p[:1].upper() + p[1:] for p in parts[1:])
        kinds = self.nullable.get(field, set()) | self.nullable.get(camel, set())
        return False in kinds

    def uses_route(self, method: str, path: str) -> bool:
        return (method, path) in self.routes or path in self.raw_paths


def norm_path(path: str) -> str:
    path = "/" + path.split("?")[0].strip("/")
    return re.sub(r"\$\{[^}]*\}|\$\w+|\{[^}]*\}", "{}", path)


# --- server contract -------------------------------------------------------------------------

SURFACES = {
    "methods": ("Methode", "in", "out"),
    "x-canonical-methods": ("Methode (kanonisch)", "in", "out"),
    "x-server-requests": ("Server-Anfrage", "out", "in"),
    "x-notifications": ("Ereignis", "out", "out"),
}


class Contract:
    def __init__(self, doc: dict, routes: dict[tuple[str, str], str]):
        self.schemas = doc["components"]["schemas"]
        self.items = {(s, m["name"]): m for s in SURFACES for m in doc.get(s, [])}
        self.routes = routes

    @classmethod
    def load(cls, repo: Path, rev: str) -> "Contract":
        doc = json.loads(git(repo, "show", f"{rev}:{CONTRACT}"))
        if len(doc.get("methods", [])) < 100:
            raise SyncError(f"RPC-Schema in {rev[:10]} unvollständig")
        spec = importlib.util.spec_from_file_location(
            "surfaces", Path(__file__).with_name("extract-gateway-contract-surfaces.py")
        )
        surfaces = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(surfaces)
        with tempfile.TemporaryDirectory() as tmp:
            archive(repo, rev, ROUTE_PATHS, Path(tmp))
            routes = surfaces.extract_all_rest_routes(Path(tmp))
        if len(routes) < 100:
            raise SyncError(f"REST-Routen in {rev[:10]} unvollständig ({len(routes)})")
        return cls(doc, {(r["method"], r["normalized_path"]): r["source"] for r in routes})

    def roots(self, key: tuple[str, str]) -> list[tuple[str, dict]]:
        _, params, result = SURFACES[key[0]]
        item = self.items[key]
        out = [(params, p["schema"]) for p in item.get("params", [])]
        if "result" in item:
            out.append((result, item["result"].get("schema", {})))
        return out

    def reach(self, schema, direction: str, seen: set[tuple[str, str]]) -> None:
        for name in refs(schema):
            if (name, direction) not in seen:
                seen.add((name, direction))
                self.reach(self.schemas.get(name, {}), direction, seen)


def refs(node) -> set[str]:
    if isinstance(node, dict):
        out = set()
        for key, value in node.items():
            out |= {value.rsplit("/", 1)[-1]} if key == "$ref" and isinstance(value, str) else refs(value)
        return out
    if isinstance(node, list):
        return set().union(*map(refs, node)) if node else set()
    return set()


def variants(schema: dict) -> dict[str, dict]:
    """Union members of a schema keyed by a coarse type name; {} means 'anything'."""
    for key in ("anyOf", "oneOf"):
        if key in schema:
            out: dict[str, dict] = {}
            for part in schema[key]:
                out.update(variants(part))
            return out
    if "$ref" in schema:
        return {"ref:" + schema["$ref"].rsplit("/", 1)[-1]: schema}
    kind = schema.get("type")
    if isinstance(kind, list):
        return {k: {**schema, "type": k} for k in kind}
    if kind is None and ("enum" in schema or "const" in schema):
        kind = "string"
    return {kind or "any": schema}


def values(schema: dict) -> set[str] | None:
    if "const" in schema:
        return {json.dumps(schema["const"])}
    return {json.dumps(v) for v in schema["enum"]} if "enum" in schema else None


def compare(old: dict, new: dict, direction: str, field: str = "") -> list[tuple[str, str, str]]:
    """(severity, field, message); severity: break, null (may be tolerated), check, add."""
    out: list[tuple[str, str, str]] = []
    a, b = variants(old), variants(new)
    label = f"`{field}`" if field else "Typ"
    # A value travels from producer to consumer; the consumer must understand all the producer emits.
    producer, consumer = (a, b) if direction == "in" else (b, a)
    lost = set(producer) - set(consumer)
    if "any" in consumer:
        lost = set()
    if "number" in consumer:
        lost.discard("integer")
    if lost:
        shown = f"{' | '.join(sorted(a))} → {' | '.join(sorted(b))}"
        out.append(("null" if lost == {"null"} else "break", field, f"{label}: Datentyp {shown}"))
    elif set(a) != set(b):
        out.append(("add", field, f"{label}: Datentyp erweitert auf {' | '.join(sorted(b))}"))
    for kind in sorted(set(a) & set(b)):
        x, y = a[kind], b[kind]
        if kind.startswith("ref:"):
            continue  # compared once under its own name
        ex, ey = values(x), values(y)
        if ex != ey:
            gone = (ex or set()) - (ey or set()) if ey is not None else set()
            added = (ey or set()) - (ex or set()) if ex is not None else set()
            if direction == "in" and ey is not None and (ex is None or gone):
                out.append(("break", field, f"{label}: Werte nicht mehr erlaubt: {', '.join(sorted(gone)) or 'nur noch feste Liste'}"))
            if added:
                sev = "check" if direction == "out" else "add"
                out.append((sev, field, f"{label}: neue Werte {', '.join(sorted(added))}"))
            if direction == "out" and gone:
                out.append(("check", field, f"{label}: Werte entfallen: {', '.join(sorted(gone))}"))
        if kind == "array":
            out += compare(x.get("items", {}), y.get("items", {}), direction, f"{field}[]")
        if kind == "object" or "properties" in x or "properties" in y:
            out += compare_object(x, y, direction, field)
    return out


def compare_object(old: dict, new: dict, direction: str, field: str) -> list[tuple[str, str, str]]:
    out = []
    a, b = old.get("properties", {}), new.get("properties", {})
    ra, rb = set(old.get("required", [])), set(new.get("required", []))
    prefix = f"{field}." if field else ""
    for name in sorted(set(a) | set(b)):
        path = prefix + name
        if name not in b:
            out.append(("break", path, f"`{path}` entfernt"))
        elif name not in a:
            if direction == "in" and name in rb:
                out.append(("required", path, f"`{path}` neu und Pflicht"))
            else:
                out.append(("add", path, f"`{path}` neu"))
        else:
            out += compare(a[name], b[name], direction, path)
            if direction == "in" and name in rb - ra:
                out.append(("required", path, f"`{path}` ist jetzt Pflicht"))
            if direction == "out" and name in ra - rb:
                out.append(("null", path, f"`{path}` kann jetzt fehlen"))
    extra_a, extra_b = old.get("additionalProperties"), new.get("additionalProperties")
    if isinstance(extra_a, dict) and isinstance(extra_b, dict):
        out += compare(extra_a, extra_b, direction, f"{field}{{}}")
    return out


def finding(level: str, item: str, area: str | None, message: str) -> dict:
    return {"id": digest(item, message), "level": level, "item": item, "area": area or "unklar", "message": message}


def diff_contract(old: Contract, new: Contract, homie: Homie) -> dict:
    found: list[dict] = []
    stats = {
        "methods_added": sorted(f"{s}:{n}" for s, n in new.items.keys() - old.items.keys()),
        "methods_removed": sorted(f"{s}:{n}" for s, n in old.items.keys() - new.items.keys()),
        "schemas_added": sorted(new.schemas.keys() - old.schemas.keys()),
        "schemas_removed": sorted(old.schemas.keys() - new.schemas.keys()),
        "schemas_changed": sorted(k for k in old.schemas if k in new.schemas and old.schemas[k] != new.schemas[k]),
        "routes_added": sorted(" ".join(r) for r in new.routes.keys() - old.routes.keys()),
        "routes_removed": sorted(" ".join(r) for r in old.routes.keys() - new.routes.keys()),
    }

    def novelty(area: str | None) -> str:
        return "egal" if area == "" else "chance"

    for key in sorted(old.items.keys() - new.items.keys()):
        label = f"{SURFACES[key[0]][0]} {key[1]}"
        found.append(finding("bruch" if homie.uses_name(key[1]) else "egal", label, topic(key[1]), "entfernt"))
    for key in sorted(new.items.keys() - old.items.keys()):
        area = topic(key[1])
        text = f"neu: {new.items[key].get('summary', '')}".strip()
        found.append(finding(novelty(area), f"{SURFACES[key[0]][0]} {key[1]}", area, text))
    for method, path in sorted(old.routes.keys() - new.routes.keys()):
        used = homie.uses_route(method, path)
        found.append(finding("bruch" if used else "egal", f"Route {method} {path}", topic(path), "entfernt"))
    for method, path in sorted(new.routes.keys() - old.routes.keys()):
        area = topic(path)
        found.append(finding(novelty(area), f"Route {method} {path}", area, f"neu ({new.routes[method, path]})"))

    # Which used / known methods reach a data type, and in which direction.
    consumers: dict[tuple[str, str], dict[str, bool]] = {}
    for key in old.items.keys() & new.items.keys():
        used = homie.uses_name(key[1])
        label = f"{SURFACES[key[0]][0]} {key[1]}"
        before, after = old.roots(key), new.roots(key)
        for contract, roots in ((old, before), (new, after)):
            for direction, schema in roots:
                seen: set[tuple[str, str]] = set()
                contract.reach(schema, direction, seen)
                for hit in seen:
                    consumers.setdefault(hit, {})[key[1]] = used
        if before != after:
            changes = []
            if [d for d, _ in before] != [d for d, _ in after]:
                changes.append(("break", "", "Parameter oder Ergebnis entfallen/ergänzt"))
            for (direction, x), (_, y) in zip(before, after):
                if x != y:
                    changes += compare(resolve(old, x), resolve(new, y), direction)
            found += judge(label, {key[1]: used}, changes, homie)

    for name in stats["schemas_changed"]:
        x, y = old.schemas[name], new.schemas[name]
        by_message: dict[str, dict] = {}
        for direction in ("in", "out"):
            users = consumers.get((name, direction))
            if not users:
                continue
            for hit in judge(f"Datentyp {name}", users, compare(x, y, direction), homie):
                best = by_message.get(hit["id"])
                if best is None or LEVELS.index(hit["level"]) < LEVELS.index(best["level"]):
                    by_message[hit["id"]] = hit
        if not by_message:
            hit = finding("egal", f"Datentyp {name}", None, "nur Beschreibung oder ohne erreichbare Methode geändert")
            hit["id"] = digest(hit["id"], json.dumps(y, sort_keys=True))
            by_message[hit["id"]] = hit
        found += by_message.values()
    for name in stats["schemas_added"]:
        found.append(finding("egal", f"Datentyp {name}", None, "neu (siehe geänderte Typen, die ihn nutzen)"))
    # A removed type matters through the methods and types that referenced it; those are judged above.
    for name in stats["schemas_removed"]:
        found.append(finding("egal", f"Datentyp {name}", None, "entfernt (Verweise einzeln bewertet)"))
    return {"stats": stats, "findings": found}


LEVELS = ["bruch", "chance", "egal"]


def resolve(contract: Contract, schema: dict) -> dict:
    while "$ref" in schema:
        schema = contract.schemas.get(schema["$ref"].rsplit("/", 1)[-1], {})
    return schema


def judge(item: str, users: dict[str, bool], changes: list[tuple[str, str, str]], homie: Homie) -> list[dict]:
    used = sorted(n for n, u in users.items() if u)
    areas = [topic(n) for n in (used or sorted(users))]
    area = next((a for a in areas if a), None if None in areas else "")
    out = []
    for severity, field, message in changes:
        leaf = re.split(r"[.\[{]", field)[-1] if not field.endswith(("[]", "{}")) else field.rstrip("[]{}").split(".")[-1]
        known = not field or homie.uses_field(leaf)
        level = "egal"
        if severity == "add":
            level = "chance" if area else "egal"
        elif used and severity == "required":
            level = "bruch"
        elif used and known:
            if severity == "break" or (severity == "null" and homie.requires_field(leaf)):
                level = "bruch"
            else:
                level = "chance"
                message += " (prüfen)"
        hit = finding(level, item, area, message)
        hit["used_by"] = used[:8]
        out.append(hit)
    return out


def release_notes(since: str) -> tuple[list[dict], str]:
    out, newest = [], since
    for rel in fetch_json(RELEASES_URL):
        stamp = rel.get("published_at") or ""
        if rel.get("draft") or rel.get("prerelease") or stamp <= since:
            continue
        newest = max(newest, stamp)
        lines = []
        for line in (rel.get("body") or "").splitlines():
            text = re.sub(r"\s*\(?\[?#\d+.*$", "", line.strip().lstrip("-*> ")).replace("**", "").strip()
            if len(text) > 25 and text[0] != "#" and "|" not in text and "http" not in text and NOTE_WORDS.search(text):
                lines.append(text[:220])
        out.append({"tag": rel["tag_name"], "url": rel["html_url"], "date": stamp[:10], "lines": lines[:15], "more": max(0, len(lines) - 15)})
    return out, newest


# --- upstream commits ------------------------------------------------------------------------


def upstream_commits(repo: Path, old: str, new: str, homie: Homie, homie_rev: str) -> list[dict]:
    out = []
    for line in git(repo, "log", "--reverse", "--no-merges", "--format=%H%x09%cs%x09%s", f"{old}..{new}").splitlines():
        sha, date, title = line.split("\t", 2)
        files = git(repo, "show", "--format=", "--name-only", sha).split("\n")[:-1]
        main = [f for f in files if f.startswith("app/src/main/")]
        code = [f.removeprefix(SOURCE_PREFIX) for f in main if f.startswith(SOURCE_PREFIX)]
        ours = [f for f in main if f in homie.files]
        cut = bool(code) and all(CUT_DIRS.match(f) for f in code)
        fix = bool(re.match(r"(fix|security|revert|hotfix)\b", title, re.I))
        noise = bool(re.match(r"(chore|ci|docs|test|build|style)\b", title, re.I)) or not main
        connection = any(re.match(r"(data/ws/[^/]+\.kt|data/remote/(?!.*ApiService))", f) for f in code)
        subject = re.sub(r"^\w+(\([^)]*\))?!?:\s*", "", title)
        scope = " ".join(re.findall(r"^\w+\(([^)]*)\)", title))
        security = bool(re.match(r"security\b", title, re.I)) or bool(re.search(r"\bcve-|vulnerab|security", title, re.I))
        urgent = not cut and (security or (fix and (bool(URGENT.search(f"{scope} {subject}")) or connection)))
        area = topic(scope) or topic(subject) or next((t for f in code if (t := topic(f))), None)
        if urgent:
            proposal = "übernehmen"
        elif cut or noise or not ours:
            proposal = "ignorieren"
        elif fix:
            proposal = "übernehmen" if area else "ignorieren"
        else:
            proposal = "Idee" if area else "ignorieren"
        clean = None
        if proposal != "ignorieren":
            res = subprocess.run(
                ["git", "-C", str(repo), "merge-tree", "--write-tree", "--name-only", f"--merge-base={sha}^", homie_rev, sha],
                capture_output=True, text=True,
            )
            clean = {0: True, 1: False}.get(res.returncode)
        out.append({
            "sha": sha[:10], "date": date, "title": title, "area": "gestrichen" if cut else (area or "sonstiges"),
            "files": [f.removeprefix(SOURCE_PREFIX) for f in ours], "missing": len(main) - len(ours),
            "proposal": proposal, "urgent": urgent, "clean": clean,
        })
    return out


# --- state and report ------------------------------------------------------------------------


def load_state() -> dict:
    path = HOME / "state.json"
    if path.exists():
        return json.loads(path.read_text())
    return {**START, "previewed": {}, "urgent_seen": [], "weekly": None, "tickets": {}, "failures": 0, "pending": None}


def save_state(state: dict) -> None:
    HOME.mkdir(parents=True, exist_ok=True)
    tmp = HOME / "state.json.tmp"
    tmp.write_text(json.dumps(state, indent=1, ensure_ascii=False, sort_keys=True))
    tmp.replace(HOME / "state.json")


def log(line: str) -> None:
    HOME.mkdir(parents=True, exist_ok=True)
    with (HOME / "sync.log").open("a", encoding="utf-8") as handle:
        handle.write(f"{dt.datetime.now().isoformat(timespec='seconds')} {line}\n")


def ensure_repo(name: str, url: str, refspecs: list[tuple[str, str]], blobless: bool = False) -> Path:
    repo = HOME / name
    if not repo.exists():
        HOME.mkdir(parents=True, exist_ok=True)
        git(HOME, "clone", "-q", "--bare", *(["--filter=blob:none"] if blobless else []), url, name)
    for source, spec in refspecs:
        git(repo, "fetch", "-q", "--force", *(["--tags"] if blobless else ["--no-tags"]), source, spec)
    return repo


def running_revision(server: Path, warnings: list[str]) -> tuple[str | None, str]:
    try:
        version = str(fetch_json(STATUS_URL)["version"])
    except Exception as exc:  # network or format; the main preview still works
        warnings.append(f"Laufende Server-Version nicht abrufbar: {exc}")
        return None, "unbekannt"
    rev = git(server, "rev-parse", "-q", "--verify", f"refs/tags/v{version}^{{commit}}", ok=(0, 1)).strip()
    if not rev:
        warnings.append(f"Kein Tag v{version} im Server-Repo; laufende Version nicht verglichen.")
    return rev or None, version


def collect(state: dict, today: dt.date) -> tuple[dict, dict]:
    """Return (report, next state). Nothing is saved here."""
    server = ensure_repo("hermes-agent.git", SERVER_URL, [(SERVER_URL, "+refs/heads/main:refs/heads/main")], blobless=True)
    repo = ensure_repo("homie.git", HOMIE_URL, [
        (HOMIE_URL, "+refs/heads/main:refs/heads/main"), (UPSTREAM_URL, "+refs/heads/main:refs/upstream/main"),
    ])
    warnings: list[str] = []
    nxt = json.loads(json.dumps(state))
    main = git(server, "rev-parse", "refs/heads/main").strip()
    running, version = running_revision(server, warnings)
    homie_rev = git(repo, "rev-parse", "refs/heads/main").strip()
    homie: Homie | None = None

    def usage() -> Homie:
        nonlocal homie
        homie = homie or Homie.load(repo, homie_rev)
        return homie

    findings: list[dict] = []
    live: list[dict] = []
    if main != state["server_main"]:
        if touches(server, state["server_main"], main):
            result = diff_contract(Contract.load(server, state["server_main"]), Contract.load(server, main), usage())
            for hit in result["findings"]:
                if hit["id"] not in nxt["previewed"]:
                    findings.append({**hit, "live": False})
                    nxt["previewed"][hit["id"]] = hit["level"]
        nxt["server_main"] = main
    if running and running != state["server_running"]:
        if touches(server, state["server_running"], running):
            result = diff_contract(Contract.load(server, state["server_running"]), Contract.load(server, running), usage())
            fresh = {f["id"]: f for f in findings}
            for hit in result["findings"]:
                known = nxt["previewed"].pop(hit["id"], None)
                if hit["id"] in fresh:
                    fresh[hit["id"]]["live"] = True
                elif known is None:
                    findings.append({**hit, "live": True})
                elif known == "bruch":
                    live.append(hit)
        nxt["server_running"] = running

    notes: list[dict] = []
    try:
        notes, nxt["release"] = release_notes(state["release"])
    except Exception as exc:
        warnings.append(f"Release-Notes nicht abrufbar: {exc}")

    head = git(repo, "rev-parse", "refs/upstream/main").strip()
    commits: list[dict] = []
    weekly = False
    if head != state["upstream"]:
        if git(repo, "merge-base", state["upstream"], head, ok=(0, 1)).strip() != state["upstream"]:
            warnings.append("Upstream-Historie wurde umgeschrieben; Bereich bitte prüfen.")
        pending = upstream_commits(repo, state["upstream"], head, usage(), homie_rev)
        last = dt.date.fromisoformat(state["weekly"]) if state["weekly"] else None
        weekly = (today.weekday() == 0 and last != today) or bool(last and (today - last).days >= 7)
        reported = set(state["urgent_seen"])
        fresh_commits = [c for c in pending if c["sha"] not in reported]
        commits = fresh_commits if weekly else [c for c in fresh_commits if c["urgent"]]
        if weekly:
            nxt.update(upstream=head, urgent_seen=[], weekly=today.isoformat())
        else:
            nxt["urgent_seen"] = sorted(reported | {c["sha"] for c in commits})

    report = {
        "version": version, "main": main[:10], "homie": homie_rev[:10], "warnings": warnings, "weekly": weekly,
        "breaks": group([f for f in findings if f["level"] == "bruch"]), "live": group(live),
        "chances": group([f for f in findings if f["level"] == "chance"]), "notes": notes, "commits": commits,
    }
    for hit in findings:
        if hit["level"] == "egal":
            log(f"egal {hit['item']}: {hit['message']}")
    for warning in warnings:
        log(f"warnung {warning}")
    return report, nxt


def touches(repo: Path, old: str, new: str) -> bool:
    return bool(git(repo, "diff", "--name-only", old, new, "--", CONTRACT, *ROUTE_PATHS).strip())


def group(findings: list[dict]) -> list[dict]:
    items: dict[str, dict] = {}
    for hit in findings:
        entry = items.setdefault(hit["item"], {
            "item": hit["item"], "area": hit["area"], "messages": [], "used_by": hit.get("used_by", []), "live": False,
        })
        entry["messages"].append(hit["message"])
        entry["live"] |= hit.get("live", False)
    for entry in items.values():
        entry["key"] = "homie-sync:bruch:" + digest(entry["item"], *sorted(entry["messages"]))
    return list(items.values())


def is_empty(report: dict) -> bool:
    return not any(report[k] for k in ("breaks", "live", "chances", "notes", "commits"))


def render(report: dict, report_id: str, tickets: dict) -> str:
    out = [f"# Homie Sync-Bericht {report_id}", "",
           f"Server läuft mit v{report['version']}, Vorschau `main` {report['main']}, Homie `main` {report['homie']}."]
    out += [f"- Hinweis: {w}" for w in report["warnings"]]
    when = lambda e: "**live**" if e["live"] else "Vorschau, noch nicht auf dem Server"  # noqa: E731
    for entry in report["breaks"]:
        out += ["", f"## BRUCH: {entry['item']}", f"- Ticket-Schlüssel: `{entry['key']}`", f"- Bereich: {entry['area']}; {when(entry)}"]
        out += [f"- {m}" for m in entry["messages"]]
        if entry["used_by"]:
            out.append(f"- In Homie genutzt über: {', '.join(entry['used_by'])}")
    if report["live"]:
        out += ["", "## JETZT LIVE (früher als Vorschau gemeldete Brüche)"]
        out += [f"- {e['item']}: {'; '.join(e['messages'])}" for e in report["live"]]
    if report["chances"] or report["notes"]:
        out += ["", f"## SAMMELTICKET server (offen: {tickets.get('server', 'keins')})"]
        for entry in sorted(report["chances"], key=lambda e: (e["area"], e["item"])):
            out.append(f"- [{entry['area']}] {entry['item']} ({when(entry)}): {'; '.join(entry['messages'])}")
        for rel in report["notes"]:
            out += ["", f"### Release {rel['tag']} ({rel['date']}) {rel['url']}"]
            out += [f"- {line}" for line in rel["lines"]] or ["- keine Zeile im Zielbild gefunden"]
            if rel["more"]:
                out.append(f"- … {rel['more']} weitere Zeilen, siehe Link")
    if report["commits"]:
        kind = "Wochenbericht" if report["weekly"] else "Sofortmeldung Sicherheit/Verbindung"
        out += ["", f"## SAMMELTICKET upstream (offen: {tickets.get('upstream', 'keins')}) – {kind}"]
        for c in report["commits"]:
            files = ", ".join(c["files"][:6]) + (f" +{len(c['files']) - 6}" if len(c["files"]) > 6 else "")
            fit = {True: "passt ohne Konflikt", False: "Konflikte", None: ""}[c["clean"]]
            extra = [x for x in (fit, f"{c['missing']} Dateien fehlen in Homie" if c["missing"] else "") if x]
            out.append(f"- `{c['sha']}` {c['date']} [{c['area']}] **{c['proposal']}**{' – SOFORT' if c['urgent'] else ''}: {c['title']}")
            out.append(f"  Homie-Dateien: {files or 'keine'}{' (' + ', '.join(extra) + ')' if extra else ''}")
    out += ["", f"Nach dem Anlegen der Tickets bestätigen: `ack {report_id}`"]
    return "\n".join(out)


def cmd_run(today: dt.date) -> int:
    state = load_state()
    if state["pending"]:
        # The last report was never acknowledged: repeat it unchanged, ticket keys prevent duplicates.
        print((HOME / "reports" / f"{state['pending']['id']}.md").read_text())
        return 0
    try:
        report, nxt = collect(state, today)
    except (SyncError, OSError, ValueError, KeyError) as exc:
        state["failures"] += 1
        save_state(state)
        log(f"fehler ({state['failures']}) {exc}")
        if state["failures"] % MAX_SILENT_FAILURES:
            print(QUIET)
            return 0
        print(f"Homie Sync schlägt seit {state['failures']} Läufen fehl: {exc}", file=sys.stderr)
        return 1
    nxt["failures"] = 0
    if is_empty(report):
        save_state(nxt)
        log("ruhig")
        print(QUIET)
        return 0
    report_id = f"{today.isoformat()}-{digest(json.dumps(report, sort_keys=True))[:6]}"
    text = render(report, report_id, state["tickets"])
    (HOME / "reports").mkdir(parents=True, exist_ok=True)
    (HOME / "reports" / f"{report_id}.md").write_text(text)
    nxt["pending"] = None
    state["failures"] = 0
    state["pending"] = {"id": report_id, "next": nxt}
    save_state(state)
    log(f"bericht {report_id}: {len(report['breaks'])} Brüche, {len(report['chances'])} Chancen, {len(report['commits'])} Commits")
    print(text)
    return 0


def cmd_ack(report_id: str, tickets: list[str]) -> int:
    state = load_state()
    if not state["pending"] or state["pending"]["id"] != report_id:
        print(f"Kein offener Bericht {report_id}", file=sys.stderr)
        return 1
    nxt = state["pending"]["next"]
    for pair in tickets:
        source, _, ticket = pair.partition("=")
        if source not in ("server", "upstream") or not re.fullmatch(r"t_[0-9a-f]+", ticket):
            print(f"Ungültig: --ticket {pair}", file=sys.stderr)
            return 2
        nxt["tickets"][source] = ticket
    save_state(nxt)
    log(f"bestätigt {report_id} {' '.join(tickets)}")
    print(f"bestätigt: {report_id}")
    return 0


def cmd_diff(old: str, new: str) -> int:
    server = HOME / "hermes-agent.git"
    homie = Homie.load(HOME / "homie.git", "refs/heads/main")
    result = diff_contract(Contract.load(server, old), Contract.load(server, new), homie)
    print(json.dumps(result, indent=1, ensure_ascii=False))
    return 0


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = parser.add_subparsers(dest="cmd", required=True)
    run = sub.add_parser("run")
    run.add_argument("--today", type=dt.date.fromisoformat, default=None)
    ack = sub.add_parser("ack")
    ack.add_argument("id")
    ack.add_argument("--ticket", action="append", default=[])
    diff = sub.add_parser("diff")
    diff.add_argument("old")
    diff.add_argument("new")
    sub.add_parser("status")
    args = parser.parse_args()
    if args.cmd == "run":
        return cmd_run(args.today or dt.date.today())
    if args.cmd == "ack":
        return cmd_ack(args.id, args.ticket)
    if args.cmd == "diff":
        return cmd_diff(args.old, args.new)
    state = load_state()
    pending = state.pop("pending")
    print(json.dumps({**state, "pending": pending and pending["id"]}, indent=1, ensure_ascii=False))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
