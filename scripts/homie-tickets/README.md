# homie-tickets: gateway plugin for the Tickets app

A Hermes dashboard plugin with reading routes, ticket actions, ticket creation and a setup checklist. It runs
the `t3auftrag` helper on the same host (`mode: local`, without a shell) or over SSH (`mode: ssh`) and passes
its JSON on. Drafting uses the active Hermes profile's configured model through the plugin SDK. Background:
[strategy paper](../../docs/design/t3-ticket-app.md), sections 3, 8 and 9; [any-repo design](../../docs/design/t3-tickets-any-repo.md);
creation flow: [ticket creation proposal](../../docs/design/t3-ticket-create.md). Interface:
[#187](https://github.com/0x21sh/homie/issues/187), "Schnittstelle (Version 1)".

```
Homie ── dashboard login ──▶ Hermes gateway ── local or SSH ──▶ t3auftrag helper ──▶ GitHub / T3 Code
```

| Route under `/api/plugins/homie-tickets` | Helper command |
|---|---|
| `GET /projects` | `projekte --json` |
| `GET /check` | `check --json` |
| `GET /overview?project=<project>` | `uebersicht <project> --json` |
| `GET /tickets/<project>/{nr}` | `stand <project> <nr> --json` |
| `PUT /tickets/<project>/{nr}` with `{"title": "…", "body": "…", "labels": ["…"]}` | `bearbeiten <project> <nr> --json`, JSON on stdin |
| `PUT /tickets/<project>/{nr}/assignee` | `zuweisen <project> <nr> --json` |
| `DELETE /tickets/<project>/{nr}/assignee` | `freigeben <project> <nr> --json` |
| `POST /tickets/<project>/{nr}/start` with `{"model": "opus", "updatedAt": "…", "foreignConfirmed": true}` | `umsetzen <project> <nr> opus --updated-at … --confirm-foreign --json` |
| `POST /tickets/<project>/{nr}/messages` with `{"text": "…"}` | `antwort <project> <nr> --json`, text on stdin |
| `POST /tickets/<project>/{nr}/merge` (no body needed) | `merge <project> <nr> --json` |
| `POST /draft` with `{"project": "<project>", "text": "…"}` | Hermes' configured model (via plugin SDK), no helper |
| `POST /tickets` with `{"project": "<project>", "title": "…", "body": "…", "labels": ["…"]}` | `issue <project> --json`, JSON on stdin |

`<project>` is any project key the helper knows (T3 project IDs and the legacy alias `homie`). The plugin only
checks that it is a safe identifier; the helper decides whether it exists and whether it is approved. The old app
keeps working unchanged.

`GET /projects` passes the helper's project list and `helperVersion` through and adds `runningVersion` (captured
when the plugin was loaded), `installedVersion` (read from `plugin.yaml` on every request, so it changes
immediately after an update without a restart) and `requiredHelperVersion`. `GET /check` returns the helper's
prerequisite checks with the same versions. The overview and detail routes also carry `viewer`, `repository`
(`canStart`, `reason`) and per ticket `authorTrusted`; the app no longer hardcodes project or owner names.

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

The routes with a body (`POST`, and `PUT /tickets/<project>/{nr}`) need `Content-Type: application/json`; `merge` needs no body. Text and body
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

Answers to reads, errors included, are reused for `cache_seconds`, and reads arriving at the same time share one
helper call. Every write runs once, is never retried and empties that cache. After `timeout` on a write the
outcome is **unknown**: the helper may still finish, so reload the ticket before trying again.

## First-time setup

You need: Hermes with the dashboard Homie already uses, T3 Code with at least one model provider signed in,
`gh` logged in (`gh auth login`), and at least one project in T3 Code with a GitHub repository. Run the gateway
steps as the user that runs Hermes. If Hermes runs in a container, all paths are inside it and must be on a
persistent volume.

Install the plugin in the **start profile** (the profile the Hermes process was started with):

```bash
hermes plugins install 0x21sh/homie/scripts/homie-tickets/plugin --enable
```

### One computer, one user (`mode: local`)

Hermes and T3 Code run as the same user on the same machine. No SSH key is needed.

1. Install the helper on that machine:

   ```bash
   mkdir -p ~/.local/bin ~/.config/t3auftrag
   install -m 755 scripts/homie-tickets/t3auftrag.py ~/.local/bin/t3auftrag
   cp scripts/homie-tickets/t3auftrag.example.json ~/.config/t3auftrag/config.json
   # Edit projects.<name>.path in ~/.config/t3auftrag/config.json.
   ```

2. Let the plugin find the helper and configure `local` mode:

   ```bash
   python3 ~/.hermes/plugins/homie-tickets/setup.py local
   ```

   `setup.py` enables the plugin, sets `mode: local` and stores the absolute `helper_path`. You can pass
   `--helper-path /path/to/t3auftrag` if the helper is elsewhere.

   **Important:** with `mode: local` the approval (`allow`) is **not a hard boundary against a bot with a
   terminal**. Hermes and T3 Code run as the same user, so a bot with a terminal can run
   `t3auftrag allow` itself, edit the configuration or call T3 directly. It only protects against mistakes and
   calls from the dashboard. If you need a hard boundary, run Hermes under a separate user and use two computers
   (`mode: ssh`), even if both are on the same machine.

3. Restart the process Homie talks to (see [Restart the right process](#restart-the-right-process)).

4. Open **Tickets** in Homie. The app shows the tickets, or a checklist with the running plugin and helper
   versions and the next step. The checklist detects an update that has not been restarted yet.

5. If agents should start or answer tickets, allow the project on the T3 machine (once per project):

   ```bash
   t3auftrag allow <project>
   ```

### Two computers (`mode: ssh`)

Hermes runs on the gateway; T3 Code and the helper run on a separate T3 machine with an SSH server.

1. On the **T3 machine**, install the helper and its configuration:

   ```bash
   mkdir -p ~/.local/bin ~/.config/t3auftrag
   install -m 755 scripts/homie-tickets/t3auftrag.py ~/.local/bin/t3auftrag
   cp scripts/homie-tickets/t3auftrag.example.json ~/.config/t3auftrag/config.json
   # Edit projects.<name>.path in ~/.config/t3auftrag/config.json.
   ```

   Take `t3auftrag.py` from the Homie release (or this repository) and check its checksum when you downloaded
   it.

2. On the **gateway**, install the plugin in the start profile if you have not yet:

   ```bash
   hermes plugins install 0x21sh/homie/scripts/homie-tickets/plugin --enable
   ```

3. On the **gateway**, run setup with the SSH user and host of the T3 machine:

   ```bash
   python3 ~/.hermes/plugins/homie-tickets/setup.py ssh <user>@<host>
   # Optional: --port 2222 --remote-helper-path /home/<user>/.local/bin/t3auftrag
   ```

   It creates `~/.ssh/homie-tickets` if missing, pins the T3 host key in
   `~/.ssh/homie-tickets_known_hosts`, prints a fingerprint to compare and prints one line for
   `authorized_keys`. It also writes `mode: ssh`, `host`, `user`, `key_file`, `known_hosts_file` and (if not 22)
   `port` into the plugin settings.

4. On the **T3 machine**, add only the printed line to `~/.ssh/authorized_keys` of `<user>`:

   ```
   restrict,command="/home/<user>/.local/bin/t3auftrag" ssh-ed25519 <public key> homie-tickets
   ```

   `command=` makes SSH run the helper whatever the client asks for; the helper reads the request from
   `SSH_ORIGINAL_COMMAND`. `restrict` turns off terminal, port, agent and X11 forwarding. Compare the printed
   fingerprint with the T3 machine's host key and continue only if they match:

   ```bash
   ssh-keygen -lf /etc/ssh/ssh_host_ed25519_key.pub
   ```

   The key is limited to the helper, **not to reading**: the helper also has writing actions (`issue`,
   `umsetzen`, `antwort`, `zuweisen`, `freigeben`, `merge`), so whoever holds the private key can create issues and start
   agents, and so can everyone who can log in to the dashboard. Keep the key readable for the Hermes user alone.

5. Restart the process Homie talks to (see [Restart the right process](#restart-the-right-process)).

6. Open **Tickets** in Homie. The checklist shows the running plugin version, helper version and the result of
   `check` on the T3 machine.

7. If agents should start or answer tickets, allow the project on the T3 machine:

   ```bash
   t3auftrag allow <project>
   ```

### Adding a new repository

No code change, no new app version and no AI are needed:

1. Add the repository as a project in T3 Code ("Add Project" or `t3 project add <folder>`). If it is already
   there, skip this step.
2. Open **Tickets** in Homie and choose the project. Tickets are immediately visible; starting is locked.
3. On the T3 machine run `t3auftrag allow <project>` and confirm. This is only needed if agents should start.
4. Refresh in Homie. "Hand to agent" is unlocked. If something is missing, the project shows the reason.

Forks with different `upstream` and `origin` remotes need `t3auftrag allow <project> --repo owner/name`; see
below.

## Restart the right process

After installing, enabling or updating the plugin you must restart **the process Homie talks to**, i.e. the one
behind the address configured in Homie. Both the gateway and a dashboard serve the same routes.

| Homie talks to | Restart |
|---|---|
| Gateway service | `hermes gateway restart` (briefly interrupts chats and bots too) |
| Own dashboard | Restart the service or terminal that runs `hermes dashboard` |

Restarting the other process changes nothing. `hermes plugins enable` only changes the configuration: do not
rely on a running process picking up a new plugin by itself. After replacing plugin files, the old code keeps
running in the process until it is restarted, without an error message. The app's checklist compares the
**running** version with the **installed** version on every refresh and shows **"Updated, but not restarted"**
when they differ.

## Updating

1. Update the plugin on the gateway:

   ```bash
   hermes plugins update homie-tickets
   ```

   Or copy `scripts/homie-tickets/plugin` over `~/.hermes/plugins/homie-tickets` again.
2. With two computers, replace `t3auftrag.py` on the T3 machine with the helper from the Homie release and
   check its checksum if downloaded.
3. Restart the process Homie talks to (see above).
4. Open the checklist in Homie. It shows `runningVersion`, `installedVersion` and `helperVersion` and names the
   next step:

   | Finding | What it means |
   |---|---|
   | `runningVersion` differs from `installedVersion` | Updated, but not restarted: restart the process Homie talks to |
   | `runningVersion` is older than the app requires | Plugin is outdated: update the plugin, then restart |
   | Helper does not match the plugin's required version | Update the helper on the T3 machine |
   | `GET /projects` answers 404 but overview answers | Plugin from before `GET /projects`: update and restart |
   | Both answer 404 | Plugin is missing, not enabled, or the wrong process was restarted |

Existing assignments and state entries keep working; state keyed `homie#<nr>` stays readable.

## Hermes profiles

The Tickets app asks the ticket routes **without** `?profile=`, so one installation in the **start profile**
(the profile the Hermes process was started with) is enough for all Hermes profiles. Do not copy the plugin or
its settings into each profile.

- All profiles show the same tickets, projects and slots. Disabling the plugin in a single other profile does
  not hide them.
- The app's remembered project selection is stored per local connection profile, not per Hermes profile.
- Kanban and other plugins keep sending their active profile; only the ticket routes skip it.
- Older app versions still send `?profile=<active profile>`. If you still use one, the plugin must also be
  enabled and configured in that profile (`hermes -p <name> …`) until the app is updated.
- If a Hermes process runs per profile with its own address, that process is its own start profile and needs
  its own installation and configuration.

## Removal

1. Gateway:

   ```bash
   hermes plugins disable homie-tickets
   rm -r ~/.hermes/plugins/homie-tickets
   rm ~/.ssh/homie-tickets ~/.ssh/homie-tickets.pub ~/.ssh/homie-tickets_known_hosts  # two computers only
   ```

2. Delete the `homie-tickets` block under `plugins.entries` in `~/.hermes/config.yaml`. Only remove other
   profiles if you explicitly installed it there for an older app version.
3. Restart the process Homie talks to.
4. On the T3 machine, delete the line ending in `homie-tickets` from `~/.ssh/authorized_keys` (two computers
   only), and remove `~/.local/bin/t3auftrag` and `~/.config/t3auftrag` if no other app uses them.

## Helper

The `t3auftrag.py` helper in this directory works directly and as an SSH forced command. Install it on the
machine that runs T3 Code and create its configuration:

```bash
mkdir -p ~/.local/bin ~/.config/t3auftrag
install -m 755 scripts/homie-tickets/t3auftrag.py ~/.local/bin/t3auftrag
cp scripts/homie-tickets/t3auftrag.example.json ~/.config/t3auftrag/config.json
# Edit projects.<name>.path in ~/.config/t3auftrag/config.json.
```

By default the helper reads `~/.config/t3auftrag/config.json`; set `T3AUFTRAG_CONFIG` to use another file. The
state file stays at `~/.local/state/t3auftrag.json` (`T3AUFTRAG_STATE` overrides it).

| Setting | Meaning |
|---|---|
| `maxActive` | Shared slot limit for all configured projects |
| `projects` | Map of project key to `path` (checkout folder) and `repo` (`owner/name` on GitHub) |
| `projects.<key>.allowed` | Optional, default `true`: whether starting and answering are allowed |
| `projects.<key>.repoConfirmed` | Optional, default `false`: the repo was named explicitly with `allow --repo` |
| `projects.<key>.recommendation.riskWords` / `easyWords` | Optional map of word to weight for `empfehlung`; extends or overrides the built-in lists per project |
| `projects.<key>.fileExtensions` | Optional list of extensions for `empfehlung`; otherwise derived from the repository's most common file extensions |
| `hidden` | Optional list of project keys hidden from the project list |
| `models` | Map of model alias to `provider` and `model` |
| `defaultModel` | Alias marked as default in the overview; optional |
| `prompt` | Task template for new threads; `{nr}`, `{repo}`, `{title}` and `{project}` are replaced. The example is English and asks the agent to answer in the language of the issue; each installation can use its own template |
| `recommendation` | Optional `complex` and `default` model aliases for `empfehlung`; defaults to `defaultModel`. `riskWords` and `easyWords` optionally extend or override the built-in word lists for all projects |

The example configuration keeps the transition values for `homie`: alias `homie`, today's models and slot limit
`3`; its prompt is now English so other installations get the same starting point. Set its `projects.homie.path`
to the existing checkout. Existing state entries keyed `homie#<nr>` remain readable; new entries are stored as
`github.com/<owner>/<repo>#<nr>` so a renamed project alias does not lose a thread. A missing or invalid
configuration answers `helper_failed` with a message naming the problem.

Before starting, the helper reads the repository's default branch and the caller's `viewerPermission` from
GitHub, fetches that branch and uses `origin/<default-branch>` as the worktree base. `READ` and `TRIAGE` are
refused with `no_write_permission`; only `WRITE`, `MAINTAIN` and `ADMIN` may start. For a foreign issue author
(`authorAssociation` other than `OWNER`, `MEMBER`, `COLLABORATOR`) the helper requires `foreignConfirmed` and
copies the checked issue text into the task. If `updatedAt` no longer matches GitHub, it refuses with
`issue_changed` so the app can reload. `homie` keeps accepting old app requests without the new metadata until
the new app is distributed; new projects require it from the start.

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
  The app shows the same report in its setup checklist.
- `projekte --json` answers `{"version": 1, "helperVersion": "0.4.0", "projects": [...]}` with `key`, `name`,
  `repo`, `allowed`, `usable`, `canStart`, `reason`, `reasonText`, repository metadata and `helperVersion`.

### `local` or `ssh`?

| | `mode: local` | `mode: ssh` |
|---|---|---|
| Where | Hermes and T3 on the same machine and user | Helper on the T3 machine, gateway connects over SSH |
| Setup | `setup.py local` | `setup.py ssh <user>@<host>` |
| Approval (`allow`) | Guard against mistakes and dashboard calls only | Boundary while the SSH user has no other access to T3 |
| A bot with a terminal on the Hermes host | Can run `allow` or call T3 itself: **not a hard boundary** | Can start allowed projects with the plugin key, cannot allow new ones |

## Settings

`setup.py` writes these settings. You can change them manually:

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

With `mode: local`, the helper is called with a fixed argument list (no shell), and message text still goes over
stdin. The approval in the helper config is then a guard against accidental dashboard starts, not a hard
boundary: a bot with a terminal on that host runs as the same user. Use `mode: ssh` with a separate user when a
hard boundary is needed.

## Tests

A stand-in script replaces `ssh` and the helper; no host is contacted. With Hermes' Python (which has `fastapi`;
add `httpx`) the plugin suite also installs the plugin into a temporary Hermes home and checks that the real
dashboard rejects requests without a login. Without `hermes-agent` that one test is skipped.

```bash
cd scripts/homie-tickets
python3 -m unittest -v test_t3auftrag test_setup
python -m unittest -v test_plugin_api
```

CI runs `test_t3auftrag` and `test_setup`; `test_plugin_api` needs FastAPI.

## Hermes plugin interface

Read from [`NousResearch/hermes-agent`](https://github.com/NousResearch/hermes-agent) at commit
[`50c16a5`](https://github.com/NousResearch/hermes-agent/tree/50c16a539ce8de5f45af19ddf32778b791f7cbc4)
(2027-01-01):

- **Routes:** `dashboard/manifest.json` names the `api` file, whose `router` is mounted under
  `/api/plugins/<name>/`. User plugins must be in `plugins.enabled`
  (`hermes_cli/web_server_dashboard.py`, `_mount_one_plugin_api`).
- **Login:** the dashboard's auth middleware covers every `/api/` route that is not listed as public, plugin
  routes included (`hermes_cli/web_server.py`, `auth_middleware` and `_dashboard_auth_gate`). The plugin adds no
  check of its own: everyone who can log in to the dashboard can read the tickets, change the assignee, start
  agents and write to them.
- **Location:** `<Hermes home>/plugins/<name>/` (`_dashboard_plugin_search_dirs`). The setup script lives at
  `<Hermes home>/plugins/homie-tickets/setup.py` after installation.
- **Docs:** `apps/docs/content/en/user-guide/features/extending-the-dashboard.md` and
  `apps/docs/content/en/developer-guide/plugins/index.md` (`config_schema`).
