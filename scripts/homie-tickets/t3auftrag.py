#!/usr/bin/env python3
"""Aufträge von Hermes an T3 Code. Funktioniert direkt und als SSH-Forced-Command.

Projekte, Modelle, Slot-Limit und Auftragsvorlage kommen aus einer Konfigurationsdatei
(siehe t3auftrag.example.json). Der Speicherort lässt sich mit T3AUFTRAG_CONFIG setzen.
"""
import fcntl, json, os, re, shlex, shutil, string, subprocess, sys, time

HOME = os.path.expanduser("~")
T3 = os.environ.get("T3AUFTRAG_T3") or f"{HOME}/.local/bin/t3"
GH = os.environ.get("T3AUFTRAG_GH") or shutil.which("gh") or "/usr/bin/gh"
GIT = os.environ.get("T3AUFTRAG_GIT") or shutil.which("git") or "/usr/bin/git"
STATE = os.environ.get("T3AUFTRAG_STATE") or f"{HOME}/.local/state/t3auftrag.json"
CONFIG = os.environ.get("T3AUFTRAG_CONFIG") or os.path.join(
    os.environ.get("XDG_CONFIG_HOME") or f"{HOME}/.config", "t3auftrag", "config.json"
)
# Sekunden. Ohne Grenzen hielte ein hängender Aufruf die Startsperre für alle fest.
CMD_TIMEOUT = 30
START_TIMEOUT = 180  # legt auch das Worktree an
LOCK_TIMEOUT = 15    # kürzer als das Limit des Gateway-Plugins (20)
ACTIVE = {"preparing", "queued", "starting", "running", "waiting"}

PROJECT_NAME = re.compile(r"[A-Za-z0-9][A-Za-z0-9_.-]{0,63}")
REPO = re.compile(r"[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")
MODEL_ALIAS = re.compile(r"[a-z][a-z0-9-]{0,31}")
PROMPT_FIELDS = {"nr", "repo", "title", "project"}

# Heuristik für die Modellwahl: viel Umfang / Zustandslogik -> complex, sonst default.
RISK_WORDS = {
    "voice": 2, "live": 2, "push": 2, "websocket": 2, "session": 1,
    "resume": 1, "reconnect": 2, "concurrency": 2, "race": 2, "state machine": 2,
    "migration": 2, "schema": 2, "refactor": 1, "gateway contract": 2,
    "chatviewmodel": 2, "viewmodel": 1,
}
EASY_WORDS = {
    "ktlint": 1, "style": 1, "format": 1, "rename": 1, "string": 1, "typo": 1,
    "theme": 1, "colour": 1, "color": 1, "doc": 1, "readme": 1, "changelog": 1,
    "script": 1,
}


class Fehler(Exception):
    def __init__(self, code, message):
        super().__init__(message)
        self.code = code


def die(msg):
    sys.exit(f"FEHLER: {msg}")


def _config_error(message):
    raise Fehler("helper_failed", f"Konfiguration: {message}")


def _config_value(raw, camel, snake, default=None):
    if camel in raw:
        return raw[camel]
    return raw.get(snake, default)


def load_config():
    """Liest und prüft die Konfigurationsdatei. Projekte, Modelle, Limit und Vorlage stehen dort."""
    try:
        with open(CONFIG, encoding="utf-8") as f:
            raw = json.load(f)
    except FileNotFoundError:
        _config_error(f"Datei fehlt: {CONFIG}")
    except OSError as e:
        _config_error(f"Datei nicht lesbar: {e}")
    except (ValueError, RecursionError) as e:
        _config_error(f"kein gültiges JSON: {e}")
    if not isinstance(raw, dict):
        _config_error("JSON-Objekt erwartet")

    max_active = _config_value(raw, "maxActive", "max_active")
    if type(max_active) is not int or max_active < 1:
        _config_error("maxActive muss eine positive ganze Zahl sein")

    models_raw = raw.get("models")
    if not isinstance(models_raw, dict) or not models_raw:
        _config_error("models fehlt oder ist leer")
    models = {}
    for alias, value in models_raw.items():
        if not isinstance(alias, str) or not MODEL_ALIAS.fullmatch(alias):
            _config_error(f"ungültiger Modellname '{alias}'")
        if isinstance(value, dict):
            provider, model = value.get("provider"), value.get("model")
        elif isinstance(value, list) and len(value) == 2:
            provider, model = value
        else:
            _config_error(f"Modell '{alias}' braucht provider und model")
        if not isinstance(provider, str) or not provider.strip() or not isinstance(model, str) or not model.strip():
            _config_error(f"Modell '{alias}' braucht provider und model")
        models[alias] = (provider.strip(), model.strip())

    default_model = _config_value(raw, "defaultModel", "default_model")
    if default_model is not None and (not isinstance(default_model, str) or default_model not in models):
        _config_error("defaultModel verweist auf kein Modell")

    projects_raw = raw.get("projects")
    if not isinstance(projects_raw, dict) or not projects_raw:
        _config_error("projects fehlt oder ist leer")
    projects = {}
    for name, value in projects_raw.items():
        if not isinstance(name, str) or not PROJECT_NAME.fullmatch(name):
            _config_error(f"ungültiger Projektname '{name}'")
        if not isinstance(value, dict):
            _config_error(f"Projekt '{name}' braucht path und repo")
        path, repo = value.get("path"), value.get("repo")
        if not isinstance(path, str) or not path.strip():
            _config_error(f"Projekt '{name}' braucht path und repo")
        if not isinstance(repo, str) or not REPO.fullmatch(repo):
            _config_error(f"Projekt '{name}': repo muss owner/name sein")
        projects[name] = (os.path.expandvars(os.path.expanduser(path.strip())), repo)

    prompt = raw.get("prompt")
    if not isinstance(prompt, str) or not prompt.strip():
        _config_error("prompt fehlt")
    try:
        fields = {field for _, field, _, _ in string.Formatter().parse(prompt) if field is not None}
    except ValueError as e:
        _config_error(f"prompt ist ungültig: {e}")
    unknown = fields - PROMPT_FIELDS
    if unknown:
        _config_error(f"prompt nutzt unbekannte Platzhalter: {', '.join(sorted(unknown))}")

    recommendation_raw = raw.get("recommendation") or {}
    if not isinstance(recommendation_raw, dict):
        _config_error("recommendation muss ein Objekt sein")
    fallback = default_model or next(iter(models))
    recommendation = {}
    for key in ("complex", "default"):
        alias = recommendation_raw.get(key, fallback)
        if not isinstance(alias, str) or alias not in models:
            _config_error(f"recommendation.{key} verweist auf kein Modell")
        recommendation[key] = alias

    return {
        "maxActive": max_active,
        "defaultModel": default_model,
        "prompt": prompt,
        "projects": projects,
        "models": models,
        "recommendation": recommendation,
    }


def usage():
    config = load_config()
    return """Aktionen:
  issue <projekt> "<Titel>"   (Beschreibung über stdin)
  issue <projekt> --json      (JSON {title,body,labels} über stdin)
  labels <projekt> --json     (bekannte Labels des Repos)
  umsetzen <projekt> <nr> [modell]
  empfehlung <projekt> <nr>  (Modell-Empfehlung aus Issue + Repo-Umfang)
  stand <projekt> <nr>
  uebersicht
  uebersicht <projekt> --json (Tickets, Phasen und Slots für die Homie-App)
  stand <projekt> <nr> --json
  offen <projekt>             (offene Issues)
  antwort <projekt> <nr>      (Text über stdin)
  zuweisen <projekt> <nr>     (Issue dem eigenen GitHub-Konto zuweisen)
  freigeben <projekt> <nr>    (eigene Zuweisung entfernen)
  zuweisen, freigeben, umsetzen <projekt> <nr> <modell> und antwort nehmen auch --json
Projekte: """ + ", ".join(config["projects"]) + (
        f"\nModelle: {', '.join(config['models'])} (ohne Modell gibt es nur die Empfehlung, es startet nichts)"
    )


def run(*cmd, cwd=None, stdin=None, timeout=None):
    timeout = timeout or CMD_TIMEOUT
    try:
        r = subprocess.run(cmd, cwd=cwd, input=stdin, capture_output=True, text=True, timeout=timeout)
    except subprocess.TimeoutExpired:
        die(f"{os.path.basename(cmd[0])} antwortet nicht (nach {timeout} s abgebrochen)")
    if r.returncode:
        die((r.stderr or r.stdout).strip())
    return r.stdout.strip()


def project(name):
    projects = load_config()["projects"]
    return projects.get(name) or die(f"unbekanntes Projekt '{name}'")


def number(s):
    return str(int(s)) if s.isdigit() else die("Issue-Nummer muss eine Zahl sein")


def stdin_text():
    text = "" if sys.stdin.isatty() else sys.stdin.read().strip()
    return text or die("Text über stdin fehlt")


def show(thread, messages=0):
    return json.loads(run(T3, "thread", "show", thread, "--messages", str(messages), "--json"))


def belegt_slot(t):
    """Threads, die nur noch ihren PR beobachten, belegen keinen Slot (homie#181)."""
    if t["status"] not in ACTIVE:
        return False
    tasks = t.get("pendingBackgroundTasks") or []
    nur_pr = bool(tasks) and all(str(b.get("taskId", "")).startswith("pull-request-watch:") for b in tasks)
    # Fehlt waitingForInput, zählt der Thread vorsichtshalber mit.
    return not (t["status"] == "waiting" and t.get("waitingForInput") is False and nur_pr)


def projekt_threads(name):
    path, _ = project(name)
    out = json.loads(run(T3, "thread", "list", "--project", path, "--json"))
    return {t["threadId"]: t for t in (out if isinstance(out, list) else out["threads"])}


def thread_oder_none(tid):
    """None nur, wenn T3 den Thread nicht mehr kennt. Andere Fehler bleiben Fehler."""
    try:
        return show(tid)["thread"]
    except SystemExit as e:
        if f"Thread {tid} is no longer available" in str(e):
            return None
        raise


def state_key(repo, nr):
    """Neue Einträge hängen am GitHub-Repo, damit ein umbenanntes Projekt sie nicht verliert."""
    return f"github.com/{repo}#{nr}"


def legacy_key(name, nr):
    return f"{name}#{nr}"


def existing_state_key(state, name, repo, nr):
    """Findet den neuen Schlüssel oder den alten Namen#Nummer-Schlüssel."""
    canonical = state_key(repo, nr)
    if canonical in state:
        return canonical
    legacy = legacy_key(name, nr)
    return legacy if legacy in state else None


def state_key_project(key):
    """Ordnet einen Zustandsschlüssel dem konfigurierten Projekt zu."""
    if "#" not in key:
        return None
    prefix = key.rsplit("#", 1)[0]
    for name, (_, repo) in load_config()["projects"].items():
        if prefix == name or prefix.lower() == f"github.com/{repo}".lower():
            return name
    return None


def aktive(state):
    """Aufträge, die einen Slot belegen. Nur "thread list" nennt den Wartegrund."""
    threads = {}
    namen = {state_key_project(k) for k in state} - {None}
    for name in namen:
        threads.update(projekt_threads(name))
    # Archivierte Threads fehlen in der Liste, gelöschte kennt T3 gar nicht mehr.
    from concurrent.futures import ThreadPoolExecutor
    fehlend = [tid for tid in state.values() if tid not in threads]
    with ThreadPoolExecutor(8) as pool:
        threads.update(zip(fehlend, pool.map(thread_oder_none, fehlend)))
    return [k for k, tid in state.items() if threads.get(tid) and belegt_slot(threads[tid])]


def load():
    try:
        with open(STATE) as f:
            return json.load(f)
    except FileNotFoundError:
        return {}


def lookup(name, nr):
    state = load()
    _, repo = project(name)
    key = existing_state_key(state, name, repo, nr)
    return (state[key] if key is not None else None) or die(f"für {name}#{nr} läuft kein Auftrag")


# --- JSON für die Homie-App (docs/design/t3-ticket-app.md, Abschnitte 4 und 8) ---

ISSUE_FIELDS = "number,title,state,url,author,assignees,labels,updatedAt"


def versuche(code, fn, *args):
    """die() beendet das Skript; für JSON wird daraus ein Fehler mit festem Code."""
    try:
        return fn(*args)
    except Fehler:
        raise
    except (SystemExit, OSError, ValueError, KeyError) as e:
        fehlt = "Could not resolve to an" in str(e) or "(HTTP 404)" in str(e)
        raise Fehler("not_found" if fehlt else code, str(e)) from e


def gh_json(*args):
    return json.loads(run(GH, *args))


def ci_stand(checks):
    failed = {"FAILURE", "ERROR", "TIMED_OUT", "ACTION_REQUIRED", "STARTUP_FAILURE"}
    if any((c.get("conclusion") or c.get("state")) in failed for c in checks):
        return "failed"
    if any(c.get("state") in {"PENDING", "EXPECTED"} or c.get("status", "COMPLETED") != "COMPLETED" for c in checks):
        return "running"
    return "passed" if checks else "none"


def phase(closed, mapped, thread, prs):
    """(Phase, Grund); die erste zutreffende Zeile der Tabelle im Strategiepapier gilt."""
    if closed:
        return "done", None
    if not mapped:
        return "open", None
    if thread is None:
        return "unknown", None
    if thread.get("waitingForInput"):
        return "needs_you", "question"
    if thread["status"] in ACTIVE - {"waiting"}:
        return "working", None
    if prs:
        states = {p["ci"] for p in prs}
        if "failed" in states:
            return "needs_you", "ci_failed"
        return "pr_open", "ci_running" if "running" in states else "ready"
    return "needs_you", "no_open_pr"


def ticket_json(name, repo, issue, state, threads, open_prs):
    key = existing_state_key(state, name, repo, issue["number"])
    tid = state.get(key) if key is not None else None
    thread = threads.get(tid) if threads is not None else None
    # Welche PRs noch offen sind, entscheidet GitHub, nicht T3.
    prs = [open_prs[p["number"]] for p in (thread or {}).get("pullRequests", [])
           if p.get("repository", "").lower() == repo.lower() and p["number"] in open_prs]
    ph, reason = phase(issue["state"] == "CLOSED", tid is not None, thread, prs)
    return {
        "number": issue["number"], "title": issue["title"], "url": issue["url"],
        "author": (issue.get("author") or {}).get("login"),
        "assignees": [a["login"] for a in issue["assignees"]],
        "labels": [l["name"] for l in issue["labels"]], "updatedAt": issue["updatedAt"],
        "phase": ph, "reason": reason, "pullRequests": prs,
        "thread": None if tid is None else {
            "id": tid, "status": (thread or {}).get("status"), "model": (thread or {}).get("model"),
            "link": (thread or {}).get("link"), "updatedAt": (thread or {}).get("updatedAt"),
        },
    }


def offene_prs(repo):
    prs = gh_json("pr", "list", "--repo", repo, "--state", "open", "--limit", "100",
                  "--json", "number,url,isDraft,statusCheckRollup")
    return {p["number"]: {"number": p["number"], "url": p["url"], "draft": p["isDraft"],
                          "ci": ci_stand(p["statusCheckRollup"] or [])} for p in prs}


def issues(repo, status, limit):
    return gh_json("issue", "list", "--repo", repo, "--limit", str(limit), "--json", ISSUE_FIELDS,
                   *(["--state", "open"] if status == "open" else ["--search", "is:closed sort:updated-desc"]))


def threads_oder_none(name):
    """None heißt: T3 antwortet nicht. Die Tickets bleiben trotzdem sichtbar."""
    try:
        return versuche("t3_unavailable", projekt_threads, name)
    except Fehler:
        return None


def slots_json(state, threads):
    used = None
    if threads is not None:
        used = [{"ticket": k, "status": threads[t]["status"]} for k, t in state.items()
                if t in threads and belegt_slot(threads[t])]
    return {"max": load_config()["maxActive"], "used": None if used is None else len(used), "occupiedBy": used or []}


def jetzt():
    import datetime
    return datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")


def uebersicht_json(name):
    from concurrent.futures import ThreadPoolExecutor
    config = load_config()
    _, repo = versuche("bad_request", project, name)
    state = load()
    with ThreadPoolExecutor() as pool:
        f_open = pool.submit(versuche, "github_unavailable", issues, repo, "open", 200)
        f_done = pool.submit(versuche, "github_unavailable", issues, repo, "closed", 10)
        f_prs = pool.submit(versuche, "github_unavailable", offene_prs, repo)
        f_threads = pool.submit(threads_oder_none, name)
        # Offene zuletzt: Sie gewinnen, falls der Suchindex hinterherhinkt.
        found = {i["number"]: i for i in f_done.result() + f_open.result()}
        prs, threads = f_prs.result(), f_threads.result()
    return {
        "version": 1, "project": name, "generatedAt": jetzt(), "t3Available": threads is not None,
        "slots": slots_json(state, threads),
        "models": [{"id": k, "model": m, "default": k == config["defaultModel"]}
                   for k, (_, m) in config["models"].items()],
        "tickets": [ticket_json(name, repo, found[n], state, threads, prs) for n in sorted(found, reverse=True)],
    }


def stand_json(name, nr):
    _, repo = versuche("bad_request", project, name)
    nr = versuche("bad_request", number, nr)
    state = load()
    issue = versuche("github_unavailable", gh_json, "issue", "view", nr, "--repo", repo,
                     "--json", ISSUE_FIELDS + ",body")
    threads = threads_oder_none(name)
    ticket = ticket_json(name, repo, issue, state, threads, versuche("github_unavailable", offene_prs, repo))
    messages = []
    if ticket["thread"] and threads is not None:
        try:
            messages = versuche("t3_unavailable", show, ticket["thread"]["id"], 3).get("messages", [])
        except Fehler:
            pass
    return {"version": 1, "project": name, "generatedAt": jetzt(), "t3Available": threads is not None,
            "slots": slots_json(state, threads), "ticket": ticket | {"body": issue["body"]},
            "messages": [{"role": m["role"], "text": m["text"]} for m in messages]}


MAX_TITLE = 300
MAX_TEXT = 20_000
MAX_LABELS = 10
LABEL = re.compile(r"[A-Za-z0-9][A-Za-z0-9 _.:-]{0,49}")


def stdin_json():
    raw = "" if sys.stdin.isatty() else sys.stdin.read()
    if not raw.strip():
        raise Fehler("bad_request", "JSON über stdin fehlt")
    try:
        data = json.loads(raw)
    except (ValueError, RecursionError):
        raise Fehler("bad_request", "ungültiges JSON über stdin") from None
    if not isinstance(data, dict):
        raise Fehler("bad_request", "JSON-Objekt erwartet")
    return data


def labels_json(name):
    _, repo = versuche("bad_request", project, name)
    rows = versuche("github_unavailable", gh_json, "label", "list", "--repo", repo,
                    "--limit", "200", "--json", "name")
    return {"version": 1, "project": name,
            "labels": [r["name"] for r in rows if isinstance(r, dict) and isinstance(r.get("name"), str)]}


def issue_json(name):
    _, repo = versuche("bad_request", project, name)
    data = stdin_json()
    title, body, labels = data.get("title"), data.get("body"), data.get("labels", [])
    if not isinstance(title, str) or not title.strip():
        raise Fehler("bad_request", "Titel fehlt")
    title = title.strip()
    if len(title) > MAX_TITLE:
        raise Fehler("bad_request", f"Titel ist länger als {MAX_TITLE} Zeichen")
    if not isinstance(body, str) or not body.strip():
        raise Fehler("bad_request", "Beschreibung fehlt")
    if len(body) > MAX_TEXT:
        raise Fehler("bad_request", f"Beschreibung ist länger als {MAX_TEXT} Zeichen")
    if not isinstance(labels, list) or len(labels) > MAX_LABELS:
        raise Fehler("bad_request", f"höchstens {MAX_LABELS} Labels erlaubt")
    if any(not isinstance(label, str) or not LABEL.fullmatch(label.strip()) for label in labels):
        raise Fehler("bad_request", "Label enthält ungültige Zeichen")
    rows = versuche("github_unavailable", gh_json, "label", "list", "--repo", repo,
                    "--limit", "200", "--json", "name")
    known = {r["name"].casefold(): r["name"] for r in rows
             if isinstance(r, dict) and isinstance(r.get("name"), str)}
    chosen = []
    for label in labels:
        canonical = known.get(label.strip().casefold())
        if canonical is None:
            raise Fehler("bad_request", f"unbekanntes Label '{label.strip()}'")
        if canonical not in chosen:
            chosen.append(canonical)
    cmd = [GH, "issue", "create", "--repo", repo, f"--title={title}", "--body-file", "-"]
    for label in chosen:
        cmd.append(f"--label={label}")
    out = versuche("github_unavailable", lambda: run(*cmd, stdin=body))
    match = re.search(r"https://github\.com/[^\s]+/issues/(\d+)", out)
    if not match:
        raise Fehler("helper_failed", "GitHub hat keine Issue-Adresse geliefert")
    return {"version": 1, "project": name, "number": int(match.group(1)), "url": match.group(0)}


def json_ausgabe(fn, *args):
    try:
        print(json.dumps(fn(*args), ensure_ascii=False))
        return
    except Fehler as e:
        code, message = e.code, str(e)
    except (SystemExit, Exception) as e:
        code, message = "helper_failed", str(e)
    print(json.dumps({"version": 1, "error": {"code": code, "message": message}}, ensure_ascii=False))
    sys.exit(1)


def text_ausgabe(fn, *args):
    """Gleiche Abläufe wie mit --json, Fehler aber wie bisher als "FEHLER: …"."""
    try:
        return fn(*args)
    except Fehler as e:
        if e.__cause__:
            raise e.__cause__
        die(e)


# --- Schreibbefehle (docs/design/t3-ticket-app.md, Abschnitte 5 und 8) ---

def antwort_json(name, nr, **felder):
    return {"version": 1, "project": name, "number": int(nr), **felder}


def zuweisung(methode, name, nr):
    """POST weist das eigene Konto zu, DELETE entfernt es. REST, weil es die neue Liste gleich mitliefert."""
    _, repo = versuche("bad_request", project, name)
    nr = versuche("bad_request", number, nr)
    # Der Endpunkt nimmt auch PR-Nummern an, deshalb vorher nachsehen.
    if versuche("github_unavailable", gh_json, "api", f"repos/{repo}/issues/{nr}").get("pull_request"):
        raise Fehler("bad_request", f"#{nr} ist ein Pull Request, kein Ticket")
    login = versuche("github_unavailable", run, GH, "api", "user", "--jq", ".login")
    issue = versuche("github_unavailable", gh_json, "api", "-X", methode,
                     f"repos/{repo}/issues/{nr}/assignees", "-f", f"assignees[]={login}")
    return antwort_json(name, nr, assignees=versuche(
        "github_unavailable", lambda: [a["login"] for a in issue["assignees"]]))


def speichern(state):
    """In einem Schritt ersetzen: "uebersicht" liest die Datei ohne Sperre."""
    with open(STATE + ".tmp", "w") as f:
        json.dump(state, f, indent=2)
    os.replace(STATE + ".tmp", STATE)


def thread_mit_branch(name, nr, branch):
    """Thread zu einem Ticket ohne Zuordnung. Nur "thread show" nennt den Branch, und das dauert
    je Thread; gefragt wird deshalb nur, wenn Branch oder Titel auf einen früheren Start deuten."""
    from concurrent.futures import ThreadPoolExecutor
    path, _ = project(name)
    threads = projekt_threads(name)
    titel = [tid for tid, t in threads.items() if (t.get("title") or "").startswith(f"#{nr} ")]
    vorhanden = run(GIT, "branch", "--list", branch, cwd=path)
    ids = list(threads) if vorhanden else titel
    with ThreadPoolExecutor(8) as pool:
        found = list(pool.map(lambda tid: (tid, show(tid)["thread"].get("branch")), ids))
    tid = next((tid for tid, b in found if b == branch), None)
    if vorhanden and not tid:
        raise Fehler("already_started", f"den Branch {branch} gibt es schon, aber keinen sichtbaren Thread dazu "
                                        "(archiviert oder gelöscht)")
    # Gleich nach dem Start kann der Branch noch fehlen; dann zählt der Titel.
    return tid or next((tid for tid, b in found if not b and tid in titel), None)


def sperren(lock):
    ende = time.monotonic() + LOCK_TIMEOUT
    while True:
        try:
            return fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
        except BlockingIOError:
            if time.monotonic() > ende:
                raise Fehler("helper_failed", "ein anderer Start läuft noch, bitte gleich noch einmal versuchen") from None
            time.sleep(0.1)


def starten(name, nr, alias):
    config = load_config()
    path, repo = versuche("bad_request", project, name)
    alias = alias.lower()
    if alias not in config["models"]:
        raise Fehler("bad_request", f"unbekanntes Modell '{alias}', möglich: {', '.join(config['models'])}")
    provider, model = config["models"][alias]
    nr = versuche("bad_request", number, nr)
    os.makedirs(os.path.dirname(STATE), exist_ok=True)
    with open(STATE + ".lock", "w") as lock:
        sperren(lock)
        state = versuche("helper_failed", load)
        key = state_key(repo, nr)
        branch = f"t3/issue-{nr}"
        existing = existing_state_key(state, name, repo, nr)
        if existing is None:
            # Bricht ein Start vor dem Speichern ab, gibt es den Thread ohne Zuordnung.
            if found := versuche("t3_unavailable", thread_mit_branch, name, nr, branch):
                state[key] = found
                speichern(state)
                existing = key
        if existing is not None:
            raise Fehler("already_started", f"{name}#{nr} hat schon einen Thread: {state[existing]}")
        active = versuche("t3_unavailable", aktive, state)
        if len(active) >= config["maxActive"]:
            raise Fehler("slots_full", f"schon {config['maxActive']} Aufträge aktiv: {', '.join(active)}")
        issue = versuche("github_unavailable", gh_json, "issue", "view", nr, "--repo", repo,
                         "--json", "title,state,url")
        # "gh issue view" nimmt auch PR-Nummern an; nur die URL verrät sie.
        if "/pull/" in issue["url"]:
            raise Fehler("bad_request", f"#{nr} ist ein Pull Request, kein Ticket")
        if issue["state"] != "OPEN":
            raise Fehler("bad_request", f"{name}#{nr} ist geschlossen")
        title = issue["title"]
        versuche("github_unavailable", lambda: run(GIT, "fetch", "origin", "main", cwd=path))
        prompt = config["prompt"].format(nr=nr, repo=repo, title=title, project=name)

        def neuer_thread():
            out = json.loads(run(T3, "thread", "start", "--json", "--title", f"#{nr} {title}",
                                 "--provider", provider, "--model", model,
                                 "--worktree", "origin/main", "--branch", branch,
                                 path, prompt, timeout=START_TIMEOUT))
            return out.get("threadId") or out["thread"]["threadId"]

        state[key] = thread = versuche("t3_unavailable", neuer_thread)
        speichern(state)
    return antwort_json(name, nr, thread={"id": thread}, model=alias)


def antworten(name, nr):
    versuche("bad_request", project, name)
    nr = versuche("bad_request", number, nr)
    versuche("helper_failed", load)
    thread = versuche("not_started", lookup, name, nr)
    text = versuche("bad_request", stdin_text)
    versuche("t3_unavailable", lambda: run(T3, "thread", "send", thread, "-", stdin=text))
    return antwort_json(name, nr, thread={"id": thread})


def empfehlung(path, repo, nr):
    config = load_config()
    meta = json.loads(run(GH, "issue", "view", nr, "--repo", repo, "--json", "title,body"))
    text = f"{meta['title']}\n{meta.get('body') or ''}"
    low = text.lower()
    score, why = 0, []
    # 1. Dateien, die das Issue nennt: existieren sie, wie groß sind sie?
    sizes = []
    for m in set(re.findall(r"[\w./-]+\.(?:kt|py|xml|sh|json|yml|md)", text)):
        f = os.path.join(path, m)
        if os.path.isfile(f):
            with open(f, "rb") as fh:
                sizes.append((sum(1 for _ in fh), m))
    if sizes:
        lines, biggest = max(sizes)
        if lines > 1500:
            score += 3
            why.append(f"{biggest} hat {lines} Zeilen (+3)")
        if len(sizes) > 3:
            score += min(3, len(sizes) // 3)
            why.append(f"{len(sizes)} berührte Dateien (+{min(3, len(sizes)//3)})")
    # 2. Wörter im Issue
    risk = sum(w for k, w in RISK_WORDS.items() if k in low)
    easy = sum(w for k, w in EASY_WORDS.items() if k in low)
    if risk:
        score += min(4, risk)
        why.append(f"Zustands-/Vertragsbegriffe im Text (+{min(4, risk)})")
    # 3. Umfang: lange Beschreibung und viele Scope-Punkte = mehr Integrationsfläche
    bullets = len(re.findall(r"(?m)^\s*[-*]\s", text))
    if len(text) > 2000:
        score += 1
        why.append(f"lange Beschreibung, {len(text)} Zeichen (+1)")
    if len(text) > 4000:
        score += 1
        why.append("sehr lange Beschreibung (+1)")
    if bullets > 8:
        score += 1
        why.append(f"{bullets} Scope-Punkte (+1)")
    # "einfach" zählt nur bei kleinen Tickets — sonst überstimmt es den Umfang
    if easy and len(text) < 1500 and bullets <= 3:
        score -= min(3, easy)
        why.append(f"einfache Änderungsklasse im Text (-{min(3, easy)})")
    complex_alias = config["recommendation"]["complex"]
    default_alias = config["recommendation"]["default"]
    pick = complex_alias if score >= 4 else default_alias
    print(f"Empfehlung: {pick} ({config['models'][pick][1]}), Score {score}")
    for w in why:
        print(f"  - {w}")
    if pick == complex_alias:
        print(f"  (Ein Anlauf wird hier teurer als der {pick.capitalize()}-Lauf über das Abo.)")
    return pick


def _main():
    args = sys.argv[1:]
    if not args:
        try:
            args = shlex.split(os.environ.get("SSH_ORIGINAL_COMMAND", ""))
        except ValueError as e:
            die(str(e))
    if args and os.path.basename(args[0]) in {"t3auftrag", "t3auftrag.py"}:
        args = args[1:]
    match args:
        case ["labels", name, "--json"]:
            json_ausgabe(labels_json, name)
        case ["issue", name, "--json"]:
            json_ausgabe(issue_json, name)
        case ["issue", name, title]:
            _, repo = project(name)
            print(run(GH, "issue", "create", "--repo", repo, "--title", title,
                      "--body-file", "-", stdin=stdin_text()))
        case ["umsetzen", name, nr, "--json"]:
            json_ausgabe(starten, name, nr, "")
        case ["umsetzen", name, nr, model, "--json"]:
            json_ausgabe(starten, name, nr, model)
        case ["umsetzen", name, nr, *rest] if len(rest) <= 1:
            path, repo = project(name)
            if not rest:
                empfehlung(path, repo, number(nr))
                die("kein Modell genannt — bitte Modell wählen: " + ", ".join(load_config()["models"]))
            done = text_ausgabe(starten, name, nr, rest[0])
            print(f"Gestartet: {name}#{done['number']}, Thread {done['thread']['id']}, "
                  f"Modell {load_config()['models'][done['model']][1]}")
        case ["zuweisen" | "freigeben" as aktion, name, nr, *rest] if rest in ([], ["--json"]):
            methode, wort = ("POST", "Zugewiesen") if aktion == "zuweisen" else ("DELETE", "Freigegeben")
            if rest:
                json_ausgabe(zuweisung, methode, name, nr)
            else:
                done = text_ausgabe(zuweisung, methode, name, nr)
                print(f"{wort}: {name}#{done['number']}")
        case ["empfehlung", name, nr]:
            path, repo = project(name)
            empfehlung(path, repo, number(nr))
        case ["uebersicht", name, "--json"]:
            json_ausgabe(uebersicht_json, name)
        case ["stand", name, nr, "--json"]:
            json_ausgabe(stand_json, name, nr)
        case ["stand", name, nr]:
            project(name)
            d = show(lookup(name, number(nr)), 3)
            t = d["thread"]
            print(f"Status: {t['status']}, offene Rückfragen: {t['pendingRequestCount']}\n{t['link']}")
            for m in d.get("messages", []):
                print(f"\n[{m['role']}] {m['text']}")
        case ["offen", name]:
            _, repo = project(name)
            state = load()
            issues = json.loads(run(GH, "issue", "list", "--repo", repo, "--state", "open",
                                    "--limit", "50", "--json", "number,title,labels"))
            if not issues:
                print("Keine offenen Issues.")
            for i in issues:
                labels = ", ".join(l["name"] for l in i["labels"])
                done = ("Auftrag läuft schon" if existing_state_key(state, name, repo, i["number"])
                        else "noch nicht vergeben")
                print(f"#{i['number']} [{labels}] {i['title']} – {done}")
        case ["uebersicht"]:
            state = load()
            if not state:
                print("Keine Aufträge.")
            for key, thread in state.items():
                t = show(thread)["thread"]
                print(f"{key}: {t['status']} – {t['title']}")
        case ["antwort", name, nr, "--json"]:
            json_ausgabe(antworten, name, nr)
        case ["antwort", name, nr]:
            text_ausgabe(antworten, name, nr)
            print("Gesendet.")
        case _:
            die("unbekannte Aktion\n" + usage())


def main():
    try:
        _main()
    except Fehler as e:
        if e.__cause__:
            raise e.__cause__
        die(e)


if __name__ == "__main__":
    main()
