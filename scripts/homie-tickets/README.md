# homie-tickets: gateway plugin for the Tickets app

A Hermes dashboard plugin with three reading routes, five ticket-action writes and a ticket-creation flow. It
runs the `t3auftrag` helper on the development server over SSH (`mode: ssh`) or directly on the same host
(`mode: local`, without a shell) and passes its JSON on; drafting uses the active Hermes profile's configured
model through the plugin SDK. The helper lives in this directory (`t3auftrag.py`) and reads the project list
from T3 Code as well as models, slot limit and prompt template from a JSON configuration file. Background:
[strategy paper](../../docs/design/t3-ticket-app.md), sections 3, 8 and 9; creation flow:
[ticket creation proposal](../../docs/design/t3-ticket-create.md). Interface:
[#187](https://github.com/0x21sh/homie/issues/187), "Schnittstelle (Version 1)"; the writing routes are
described below.

```
Homie ── dashboard login ──▶ Hermes gateway ── SSH, forced command ──▶ dev: t3auftrag
```

| Route under `/api/plugins/homie-tickets` | Helper command |
|---|---|
| `GET /projects` | `projekte --json` |
| `GET /overview?project=<project>` | `uebersicht <project> --json` |
| `GET /tickets/<project>/{nr}` | `stand <project> <nr> --json` |
| `PUT /tickets/<project>/{nr}/assignee` | `zuweisen <project> <nr> --json` |
| `DELETE /tickets/<project>/{nr}/assignee` | `freigeben <project> <nr> --json` |
| `POST /tickets/<project>/{nr}/start` with `{"model": "opus", "updatedAt": "…", "foreignConfirmed": true}` | `umsetzen <project> <nr> opus --updated-at … --confirm-foreign --json` |
| `POST /tickets/<project>/{nr}/messages` with `{"text": "…"}` | `antwort <project> <nr> --json`, text on stdin |
| `POST /tickets/<project>/{nr}/merge` (no body needed) | `merge <project> <nr> --json` |
| `POST /draft` with `{"project": "<project>", "text": "…"}` | Hermes' configured model (via plugin SDK), no helper |
| `POST /tickets` with `{"project": "<project>", "title": "…", "body": "…", "labels": ["…"]}` | `issue <project> --json`, JSON on stdin |

`<project>` is any project key the helper knows (T3 project IDs and the legacy alias `homie`). The plugin
only checks that it is a safe identifier; the helper decides whether it exists and whether it is approved.
The old app keeps working unchanged.

`GET /projects` passes the helper's project list and `helperVersion` through and adds `runningVersion`
(captured when the plugin was loaded) and `installedVersion` (read from `plugin.yaml` on every request, so it
changes immediately after an update without a restart). The helper answers `projekte --json` with its project
entries (key, name, repo, permissions, `canStart`, `reason`) and `helperVersion`. The overview and detail
routes also carry `viewer`, `repository` (`canStart`, `reason`) and per ticket `authorTrusted`; the app no
longer hardcodes project or owner names.

Successful writes answer `{"version": 1, "project": "…", "number": 7, …}` plus:

| Route | Additional fields |
|---|---|
| `assignee` | `assignees`: the logins after the change |
| `start` | `thread.id`, `model` |
| `messages` | `thread.id` |
| `merge` | `mergedPullRequest`: the number of the squash-merged pull request |
| `tickets` (new issue) | `number`, `url` |

`POST /draft` answers `{"version": 1, "promptVersion": "ticket-draft-v1", "draft": {"title": "…", "body": "…",
"labels": ["…"]}}` and never creates anything. Labels are optional and limited to existing repository labels.

The `POST` routes with a body need `Content-Type: application/json`; `merge` needs no body. Text and body
are limited to 20,000 characters, titles to
300 characters and labels to 10 safe names. For a start, `updatedAt` is the issue timestamp the app showed and
`foreignConfirmed` is the second confirmation for an untrusted author. Both fields are optional for older app
versions talking to `homie`; when present the plugin turns them into validated helper options (`--updated-at`,
`--confirm-foreign`).

| Error code | HTTP | Meaning |
|---|:-:|---|
| `bad_request` | 400 | Unknown project, model or invalid number or body |
| `not_allowed` | 403 | The project is not approved for starts or replies (`not_approved`, `forbidden` are accepted too) |
| `not_found` | 404 | The issue does not exist |
| `already_started` | 409 | The ticket has a thread, or one with the branch `t3/issue-<nr>` exists |
| `not_started` | 409 | Message to a ticket without a thread |
| `slots_full` | 409 | All slots are taken |
| `issue_changed` | 409 | The issue changed since the app showed it; reload and try again |
| `foreign_author` | 409 | The issue author is not a collaborator and was not explicitly confirmed |
| `not_mergeable` | 409 | The ticket has no single open, non-draft, green and mergeable pull request |
| `no_write_permission` | 403 | The GitHub account has no write access to the repository |
| `github_unavailable` | 502 | The helper could not query GitHub |
| `helper_failed` | 502 | The helper failed, answered nonsense, or the plugin is not configured (see `message`) |
| `draft_failed` | 502 | The model answered without a usable title/body draft |
| `dev_unreachable` | 503 | SSH failed: network, host key or login (details in the dashboard log) |
| `t3_unavailable` | 503 | The helper could not reach T3 |
| `model_unavailable` | 503 | The active Hermes profile's configured model could not run the draft |
| `timeout` | 504 | No answer within `timeout_seconds` (or `draft_timeout_seconds` for `/draft`) |

Answers to reads, errors included, are reused for `cache_seconds`, and reads arriving at the same time
share one SSH call. Every write runs once, is never retried and empties that cache. After `timeout` on a
write the outcome is **unknown**: the helper may still finish, so reload the ticket before trying again.

## Helper

The `t3auftrag.py` helper in this directory works directly and as an SSH forced command. Install it on the
machine that runs T3 Code and create its configuration:

```bash
mkdir -p ~/.local/bin ~/.config/t3auftrag
install -m 755 scripts/homie-tickets/t3auftrag.py ~/.local/bin/t3auftrag
cp scripts/homie-tickets/t3auftrag.example.json ~/.config/t3auftrag/config.json
# Edit projects.<name>.path in ~/.config/t3auftrag/config.json.
```

By default the helper reads `~/.config/t3auftrag/config.json`; set `T3AUFTRAG_CONFIG` to use another file.
The state file stays at `~/.local/state/t3auftrag.json` (`T3AUFTRAG_STATE` overrides it).

| Setting | Meaning |
|---|---|
| `maxActive` | Shared slot limit for all configured projects |
| `projects` | Map of project key to `path` (checkout folder) and `repo` (`owner/name` on GitHub) |
| `projects.<key>.allowed` | Optional, default `true`: whether starting and answering are allowed |
| `projects.<key>.repoConfirmed` | Optional, default `false`: the repo was named explicitly with `allow --repo` |
| `hidden` | Optional list of project keys hidden from the project list |
| `models` | Map of model alias to `provider` and `model` |
| `defaultModel` | Alias marked as default in the overview; optional |
| `prompt` | Task template for new threads; `{nr}`, `{repo}`, `{title}` and `{project}` are replaced. The example is English and asks the agent to answer in the language of the issue; each installation can use its own template |
| `recommendation` | Optional `complex` and `default` model aliases for `empfehlung`; defaults to `defaultModel` |

The example configuration keeps the transition values for `homie`: alias `homie`, today's models and
slot limit `3`; its prompt is now English so other installations get the same starting point. Set its
`projects.homie.path` to the existing checkout. Existing state entries keyed `homie#<nr>` remain readable;
new entries are stored as `github.com/<owner>/<repo>#<nr>` so a renamed project alias does not lose a thread.
A missing or invalid configuration answers `helper_failed` with a message naming the problem.

Before starting, the helper reads the repository's default branch and the caller's `viewerPermission` from
GitHub, fetches that branch and uses `origin/<default-branch>` as the worktree base. `READ` and `TRIAGE`
are refused with `no_write_permission`; only `WRITE`, `MAINTAIN` and `ADMIN` may start. For a foreign issue author
(`authorAssociation` other than `OWNER`, `MEMBER`, `COLLABORATOR`) the helper requires `foreignConfirmed`
and copies the checked issue text into the task. If `updatedAt` no longer matches GitHub, it refuses with
`issue_changed` so the app can reload. `homie` keeps accepting old app requests without the new metadata
until the new app is distributed; new projects require it from the start.

### Projects from T3, allow, hide and check

The helper reads the visible projects from the running T3 Code server with a short-lived session that only has
`orchestration:read` and is revoked immediately after reading (`t3 auth session issue --scope orchestration:read
--ttl 1m`). The URL comes from T3's `server-runtime.json`; `T3AUFTRAG_RUNTIME` can point to another file. A T3
version that rejects the protocol or response shape answers `t3_unsupported` with a clear message instead of an
empty project list. Projects that are already in `projects` keep working from the configuration if T3 is
unavailable.

```bash
t3auftrag projekte [--json]  # visible T3/config projects, status and reason
t3auftrag allow <project> [--repo owner/name]
t3auftrag hide <project>
t3auftrag check [--json]     # prerequisites in order, with the next step at the first failure
```

`projects` is accepted as an alias of `projekte`.

- New T3 projects with a GitHub repo are visible without a code change, but starting and answering are off
  until the owner runs `allow` locally on the T3 machine. `allow` shows folder, repo, visibility and base branch
  and asks for confirmation; it refuses archived repos, repos with Issues disabled and repos without write
  permission.
- When `upstream` and `origin` point to different GitHub repos (a fork), `allow` requires `--repo owner/name` and
  stores `repoConfirmed`; until then starting and answering fail with `ambiguous_repo`. If T3 later reports a
  different repo than the approval, the approval is invalid (`repo_mismatch`).
- `hide` writes the project key to `hidden`. `allow` unhides it again. Both commands refuse to run over SSH
  (`SSH_ORIGINAL_COMMAND` is set), so the plugin key cannot grant itself access.
- Projects without a Git repo, with an unsupported provider, with Issues disabled, or archived are shown with
  their reason and cannot be started. Starting or answering without approval fails with `not_allowed`; other
  rejection codes are `no_git_repo`, `unsupported_provider`, `issues_disabled`, `archived`, `project_archived`,
  `repo_mismatch`, `ambiguous_repo` and `no_write_permission`.
- `check` checks, in order: configuration/helper, T3 running and supported, `gh` logged in, at least one usable
  project, and a selectable model. It prints no tokens and no paths and names the next step at the first failure.
- `projekte --json` answers `{"version": 1, "helperVersion": "0.3.0", "projects": [...]}` with `key`, `name`,
  `repo`, `allowed`, `usable`, `canStart`, `reason`, `reasonText`, repository metadata and `helperVersion`.
  The plugin exposes this list through `GET /projects`; the app lets the user pick any usable project and
  shows not-approved ones as view only with the `allow` command. Overview and detail also carry `viewer`
  and repository `canStart`/`reason`, so the app needs no hardcoded project or owner name.

## Installation

To update an installed plugin, copy `scripts/homie-tickets/plugin` over it again (step 5) and restart
the dashboard.

You need: Hermes with the dashboard you already use for Homie, an OpenSSH client on the gateway host,
and on `dev` an SSH server plus a working `~/.local/bin/t3auftrag` that knows the commands above
(`uebersicht <project> --json`, `issue <project> --json` and `labels <project> --json` print JSON), configured as described
under [Helper](#helper). Replace `<host>` and `<user>` with the development server and the user that runs T3 Code
there.
Run the gateway steps as the user that runs Hermes. If Hermes runs in a container, all paths are paths
inside it and have to be on a persistent volume.

### 1. Gateway: create the key

The key is only for this plugin. It has no passphrase because nobody is there to type one.

```bash
mkdir -p ~/.ssh && chmod 700 ~/.ssh
ssh-keygen -t ed25519 -N '' -C homie-tickets -f ~/.ssh/homie-tickets
cat ~/.ssh/homie-tickets.pub
```

### 2. dev: allow the key to run the helper only

Add one line to `~/.ssh/authorized_keys` of `<user>`, with the public key from step 1:

```
restrict,command="/home/<user>/.local/bin/t3auftrag" ssh-ed25519 <public key> homie-tickets
```

`command=` makes SSH run the helper whatever the client asks for; the helper reads the request from
`SSH_ORIGINAL_COMMAND`. `restrict` turns off terminal, port, agent and X11 forwarding.

The key is limited to the helper, **not to reading**: the helper also has writing actions (`issue`,
`umsetzen`, `antwort`, `zuweisen`, `freigeben`, `merge`), so whoever holds the private key can create issues and
start agents. With the ticket creation flow (#202) the plugin now also sends `issue`: everyone who can log
in to the dashboard can create issues in configured projects, change assignees, start agents and write to them. Keep the
key readable for the Hermes user alone and add a plugin permission before giving dashboard access to more
people.

### 3. Gateway: pin the host key

```bash
ssh-keyscan -t ed25519 <host> > ~/.ssh/homie-tickets_known_hosts
ssh-keygen -lf ~/.ssh/homie-tickets_known_hosts
```

Compare the fingerprint with the output of `ssh-keygen -lf /etc/ssh/ssh_host_ed25519_key.pub` on
`dev`. Continue only if they match.

### 4. Gateway: test SSH on its own

```bash
homie_ssh() {
  ssh -F /dev/null -T -i ~/.ssh/homie-tickets -o BatchMode=yes -o IdentitiesOnly=yes \
    -o IdentityAgent=none -o StrictHostKeyChecking=yes \
    -o UserKnownHostsFile="$HOME/.ssh/homie-tickets_known_hosts" <user>@<host> "$1"
}
homie_ssh "uebersicht homie --json"   # JSON with "version": 1
homie_ssh "id"                        # must fail with "unbekannte Aktion", not show a user id
```

### 5. Gateway: install and configure the plugin

Hermes loads your own plugins from `~/.hermes/plugins/` (`$HERMES_HOME/plugins`), outside its source
checkout, so updating Hermes leaves them in place. From a checkout of this repository:

```bash
mkdir -p ~/.hermes/plugins
cp -r scripts/homie-tickets/plugin ~/.hermes/plugins/homie-tickets
hermes plugins enable homie-tickets

key=plugins.entries.homie-tickets.settings
hermes config set $key.mode ssh
hermes config set $key.host <host>
hermes config set $key.user <user>
hermes config set $key.key_file '~/.ssh/homie-tickets'
hermes config set $key.known_hosts_file '~/.ssh/homie-tickets_known_hosts'
```

| Setting | Default | |
|---|---|---|
| `mode` | `ssh` | `ssh` or `local`; `local` runs the helper on the gateway host without a shell |
| `host`, `user`, `key_file` | – | Required in `ssh` mode |
| `known_hosts_file` | SSH default | `ssh` mode; path without spaces |
| `port` | `22` | `ssh` mode |
| `helper_path` | `t3auftrag` | `local` mode executable (absolute path or name on `PATH`) |
| `timeout_seconds` | `20` | Keep below the app's 30 s |
| `cache_seconds` | `10` | `0` only merges simultaneous requests |
| `draft_timeout_seconds` | `60` | Time limit for one `/draft` model call |

With `mode: local`, Hermes and T3 run as the same user. The helper is called with a fixed argument list (no
shell), and message text still goes over stdin. The approval in the helper config is then a guard against
accidental dashboard starts, not a hard boundary: a bot with a terminal on that host runs as the same user.
Use `mode: ssh` with a separate user when a hard boundary is needed.

Then restart the process that serves the dashboard so it mounts the routes (`hermes gateway restart` if
that is the gateway, otherwise your dashboard service).

**Profiles:** Homie asks the homie-tickets routes without `?profile=`, so one installation in the profile
the dashboard was started with serves every Hermes profile. Other plugins such as Kanban still send the
active profile. Old app versions keep sending the profile, so existing copies in other profiles can stay
until they are updated.

### 6. Test the routes

Without a login the dashboard must refuse:

```bash
curl -i 'http://<dashboard>/api/plugins/homie-tickets/overview?project=homie'   # 401
```

Logged in (the browser session of a dashboard with sign-in, or the `X-Hermes-Session-Token` header on a
loopback dashboard), the same URL returns the overview, and `/tickets/homie/186` one ticket. An error
body names the cause; see the table above and the dashboard log. With `dev` switched off the answer is
`dev_unreachable` or `timeout`.

## Removal

1. Gateway:

   ```bash
   hermes plugins disable homie-tickets
   rm -r ~/.hermes/plugins/homie-tickets
   rm ~/.ssh/homie-tickets ~/.ssh/homie-tickets.pub ~/.ssh/homie-tickets_known_hosts
   ```

2. Delete the `homie-tickets` block under `plugins.entries` in `~/.hermes/config.yaml` (and in other
   profiles where an old app version required a copy).
3. Restart the dashboard.
4. On `dev`, delete the line ending in `homie-tickets` from `~/.ssh/authorized_keys`.

## Tests

The helper tests need only the Python standard library and run offline in CI. A stand-in script replaces
`t3`, `gh` and `git`; no host is contacted and no agent is started.

```bash
cd scripts/homie-tickets && python3 -m unittest -v test_t3auftrag
```

For the plugin tests a stand-in script replaces `ssh`; no host is contacted. With Hermes' Python (which has
`fastapi`; add `httpx`) the suite also installs the plugin into a temporary Hermes home and checks that the
real dashboard rejects requests without a login. Without `hermes-agent` that one test is skipped.

```bash
cd scripts/homie-tickets && python3 -m unittest -v test_plugin_api
```

The plugin tests cover both `ssh` and `local` modes, arbitrary project keys, `GET /projects` versions
(installed version changing without a restart), and helper rejection of unapproved projects on every write
route. They are not part of CI.

## Hermes plugin interface

Read from [`NousResearch/hermes-agent`](https://github.com/NousResearch/hermes-agent) at commit
[`50c16a5`](https://github.com/NousResearch/hermes-agent/tree/50c16a539ce8de5f45af19ddf32778b791f7cbc4)
(2027-01-01):

- **Routes:** `dashboard/manifest.json` names the `api` file, whose `router` is mounted under
  `/api/plugins/<name>/`. User plugins must be in `plugins.enabled`
  (`hermes_cli/web_server_dashboard.py`, `_mount_one_plugin_api`).
- **Login:** the dashboard's auth middleware covers every `/api/` route that is not listed as public, plugin
  routes included (`hermes_cli/web_server.py`, `auth_middleware` and `_dashboard_auth_gate`). The
  plugin adds no check of its own: everyone who can log in to the dashboard can read the tickets, change
  the assignee, start agents and write to them.
- **Location:** `<Hermes home>/plugins/<name>/` (`_dashboard_plugin_search_dirs`).
- **Docs:** `apps/docs/content/en/user-guide/features/extending-the-dashboard.md` and
  `apps/docs/content/en/developer-guide/plugins/index.md` (`config_schema`).
