# Homie – Changelog

Homie (formerly Hermes 0x21) is an independently maintained Android fork of
[Hermes Mobile](https://github.com/Hy4ri/hermes-mobile) by M57 (Hy4ri). This changelog lists everything the fork
adds or changes compared with upstream Hermes Mobile. Upstream's own history stays in its repository.

Format: [Keep a Changelog](https://keepachangelog.com/en/1.1.0/). Versioning: [Semantic Versioning](https://semver.org/).

## [Unreleased]

## [1.6.21] - 2027-01-02

### Added

- T3 Code (formerly Tickets): a Tickets app for T3-based work — a read-only ticket list, creating tickets (type or dictate, the AI drafts the whole issue), "Assign to me" with undo, "Hand to agent" with model choice and confirmation (warns about issues written by others), replying to an agent's thread, and a Merge button in the ticket detail for a ready pull request (#187, #189, #202, #215). A failed or timed-out action is never sent again automatically. Needs the updated `homie-tickets` plugin on the gateway.
- T3 Code works with any repository: projects are picked from T3, per-project settings control allowed and hidden projects, and starts are safe by default (default branch, prompt template, checks on foreign or changed issues); project ids with colons are accepted (#200, #206, #207, #208, #209, #210, #237).
- Chat: swipe a message to reply, tap a quote to jump to its original message, and pin individual messages (#167, #168, #170).
- Markdown tables in chat can be sorted locally — ascending, descending, or back to the original order; numbers, dates and currencies are read in the phone's locale (#176).
- Notifications: temporarily mute a bot (#171).
- Activities: upcoming and watched tasks (#173).
- Apps: a file and artifact library across chats (#174).
- Android home screen status widget showing open decisions and running agents (#175).
- Orbit home: the first three bottom-navigation slots can be configured from the app drawer (#179).
- Speech providers: pick the STT provider and model, including Gemini live mode (#191, #193).
- Bot provider settings: choose the memory provider (#192).
- Routines: create a routine from one sentence (#199).
- Chat: unsent drafts, including their attachments, are restored (#172).
- Setup: a setup command for the gateway and an in-app setup checklist (#211).
- T3 Code: tickets can be edited in the app — change title, body and fields and save (#240).

### Changed

- Chat profile settings: the Profil block is flattened into the main navigation; Verlauf and Gruppen are gone (#225).
- Groups now open from a tile in the home app drawer instead of the chat ⋯ menu (#226, #245).
- Analytics: provider usage limits moved to the top of the screen, and the estimated cost item is removed (#183, #184).
- A chat with unread replies opens at the first one, below a "New messages" divider. Opening or leaving a chat no longer marks it read on the server: Homie tracks how far this phone has read and updates its own badges; other devices keep the unread badge until you use "Mark all read" (#169).

### Fixed

- Chat: tool-call milestone dividers no longer pile up under a collapsed turn-wide tool group (#165).
- T3 ticket helper: works with older `gh` versions and with projects that are not git repositories (#241, #244).

## [1.6.19] - 2027-01-01

### Changed

- Settings → About: a new button checks GitHub for a stable update right away and asks before downloading it (#160).

### Removed

- The release-candidate update channel and its opt-in; only stable releases are offered (#160).

### Fixed

- Chat: there is a gap below the grouped reasoning chip again (#161).

## [1.6.18] - 2027-01-01

### Changed

- Chat: reasoning steps are grouped per assistant turn into one card; tapping it expands or collapses all the
  steps of that turn (#147).
- Progress bars: the wavy progress strips (e.g. on a running Kanban ticket and in the usage limits) are now
  straight bars with a smoothly animated progress (#148).
- Classic home: the search field placeholder is centred in the field (#144).

### Removed

- The global accent colour for Halo (#146) is gone again; the per-profile colour picker is back.
- The separate text colour setting for your own chat bubbles (#152) is removed along with it.

## [1.6.17] - 2027-01-01

### Changed

- Release packaging for the 1.6.16 colour settings: no user-facing changes beyond 1.6.16; this build carries the
  accent colour and own-bubble text colour settings released in 1.6.16 together with the corrected changelog.

## [1.6.16] - 2027-01-01

### Added

- Appearance: the text colour of your own chat bubbles (the accent-filled bubbles you write) can be chosen
  separately, under Settings → Appearance next to the accent colour. Auto keeps the automatic contrast colour;
  only your own bubble text changes, nothing else in the app (#152).

## [1.6.15] - 2027-01-01

### Changed

- Appearance: one global accent colour for Halo, set under Settings → Appearance. The per-profile colour picker is
  gone; stored profile colours are no longer read (#146).
- Chat: reasoning steps are grouped per assistant turn into one card; tapping it expands or collapses all the
  steps of that turn (#147).
- Progress bars: the wavy progress strips (e.g. on a running Kanban ticket and in the usage limits) are now
  straight bars with a smoothly animated progress (#148).
- Classic home: the search field placeholder is centred in the field (#144).

## [1.6.14] - 2027-01-01

### Changed

- Halo home: the bottom-right new-message button shows a pencil instead of the add-post icon (#141).

## [1.6.13] - 2026-12-31

### Added

- Analytics shows the subscription usage limits (e.g. Claude, ChatGPT/Codex): one card per provider with each
  window's used share and reset countdown, per account for credential pools (#130).

### Changed

- Halo home: a permanent search field in the bottom bar replaces the magnifier button (#126).
- Halo home: the bottom-right button is now a pencil that starts a new chat with a picked bot. The activity
  feed stays reachable through the apps sheet (#131).
- Home menus: "New group chat" is now just "Group chat" (#132).
- New defaults: the app font is Nunito and chat text starts at 1.05×. A stored chat text size stays; installs
  without a stored font, including those that had picked Inter, move to Nunito (#127).

## [1.6.12] - 2026-12-31

### Added

- Chat/inbox: while a bot is waiting for your answer to a clarification question, that now shows
  as its activity ("Question timeout just restarted") instead of looking idle.
- Approvals: the server approval kind `spend` is accepted and shown like the other kinds.
- Kanban: you can edit a task's title, priority, workspace, skills and goal mode, and unlink its parents.

### Changed

- Sending a message while a bot is still working now steers the running turn instead of silently
  queuing it (new default); an explicitly chosen queue mode still queues.
- Classic layout: long-press menus match Halo's (order: call, chat, group, history), and the
  activity button and the chat/call/new-group bot menu are fixed.
- Classic chat: the header, composer and model picker now match Halo's, in the classic colours.
- Halo/Classic home list: row clocks are centred.
- Chat: tool outputs of a turn are grouped behind one expandable line (Settings → Chat → "Group tool outputs").
- App design now offers Halo (the classic layout, now the default) and Orbit. The retired
  Grok × Gemini layout falls back to Halo.
- Halo keeps the centered chat header and floating composer. Tool outputs are grouped by turn.
- History replaces the separate recent-chats list. The chosen app font also applies to code and logs.
- Halo home: the activity button uses a feed icon instead of the reload glyph.
- Model picker: shows the reasoning effort the server is configured for (`Configured reasoning: …`).
- Orbit: the Agenten tab in the bottom bar uses the new A3 icon — a filled disc with two slanted
  cut-out, up-right-looking eyes — instead of the stock robot glyph.

## [1.6.11] - 2026-12-30

### Added

- Settings → Darstellung → App-Design lets you pick the app's look: **Halo** (default, the
  Grok × Gemini layout), **Orbit** and **Classic**. Switching is live without a restart.
- Settings → Darstellung → App-Design offers a third option, **Classic** („Klassisch“): the
  Homie look from before the design branches, alongside Halo (default) and Orbit. Switching is
  live without a restart; the saved id is `classic`.

### Changed

- Settings → Darstellung → App-Design: the default design is now called **Halo** instead of
  "Grok × Gemini". Its persisted id `grok_gemini` and the default selection are unchanged.
- Orbit: the top bar no longer shows the brand mark and name; the new-message action moved
  into the top bar, and the row clocks are centred.
- Chat: the model pill is gone from the chat header in both designs (Grok × Gemini and Orbit);
  avatar and bot name get the freed room. Model and reasoning stay selectable in the composer
  toolbar's model · reasoning pill.
- Chat: the overflow menu now starts with Home, Chats and History.
- Chat: a follow-up message sent while the bot is still working is steered directly into the
  running turn instead of waiting in the queue.
- Model picker: provider groups open collapsed and the active provider is marked in blue.
- Home: the section heading above the other bots is gone in both designs; the agent list
  now starts directly below the main agent.
- Home: the "All bots" heading in the minimal layout is gone in both designs.
- Home: while a bot is working, only its work ring is shown — the "Working…" label is gone.
- Home: headings, hero and list styles on the start page now follow the chosen app font.
- Orbit: the keep-screen toggle on the live call is now visibly on and off.

### Fixed

- Orbit: the live-call buttons (audio route, mute, hang up) form one centred group at the bottom
  of the call screen with equal outer margins and even gaps.
- Chat: interrupting a busy bot with a queued message no longer loses that message; the send
  still submits after the interrupt acknowledgement.

## [1.6.10] - 2026-12-30

### Fixed

- Retrying a pending chat message now says why it was refused instead of doing nothing; a late
  interrupt acknowledgement no longer leaves the message stuck as undelivered.

## [1.6.9] - 2026-12-29

### Added

- Home: a long press on the inbox icon opens the "Mark all as read" action (same wording as in the
  chats menu), which marks every unread inbox message of all bots as read.

### Changed

- Home: the always-visible search bar at the bottom is gone. A magnifier button now sits right next
  to the apps button in the bottom-left corner, in the same size and colours; tapping it opens the
  search field (same behaviour as before) and a close button next to it closes it again.
- New defaults: the bot accent colour is `#314B92` instead of `#263B50`, the app font is Inter instead of the
  system sans serif, and chat text starts at 100 % (1.0×) instead of 1.15×. Bots without a stored colour and
  stores without a stored font move to the new defaults; a stored chat text size stays as it is.

## [1.6.8] - 2026-12-29

### Fixed

- Fixed a crash on startup after the 1.6.7 update.

## [1.6.7] - 2026-12-29

### Changed

- Setting a main model opens a redesigned sheet: the reasoning level is a card with a five-step dial
  (with stop marks, a value pill and a short explanation, plus an info card when the model has only
  one level or none), and providers and models are cards with a monogram, a model-count pill and an
  "Active" marker. Tapping a provider expands its group with hairline separators and a highlighted
  row with a check mark for the current model; the search field is a pill, and the pinned and
  "use default" entries are cards of their own.
- Bot chats list: chats are shown as cards with a tile, a two-line message preview, a pin icon, an
  accent history pill and an unread card with a dot. Long-pressing a chat opens an action sheet in
  the same card look (rename, pin, select, delete); selecting one switches to a selection mode with
  checkboxes and a bar to select all, pin or delete several chats at once.

### Removed

- Local group chats are gone — the Groups screen and the home screen now show hosted rooms only.
  Creating a room asks for a room name and 2–6 bots (including seats for a remote host);
  deleting a room asks for confirmation and removes it permanently.

## [1.6.6] - 2026-12-29

### Changed

- Chat composer: the live-call button between the model picker and the microphone now shows the same
  phone handset icon as the call button on the home screen.
- Home: the phone button next to the compose button no longer offers a group chat - its bot picker
  has no group switch, since it only starts a live call with a single bot.

### Removed

- The "continue the last live call" banner ("Weiter, wo ihr aufgehört habt") is gone again: after a live
  call ends, only the `Sprachchat · MM:SS` chip stays in the transcript.
- Side chats as a tab strip in the bot chat are removed again: the chat shows one conversation per
  bot as before, with no branch tabs, no "+ New" and no side-chat cleanup. Side sessions that were
  already created stay on the server as ordinary sessions.
- Settings → General → Behavior: the global "Keep screen awake" switch is gone. Only the live
  call's own button at the top of the full-screen call view keeps the screen on, and only for the
  duration of that call; a new call starts with it off. The old stored value is ignored.

## [1.6.5] - 2026-12-29

### Added

- Activity view (home app drawer → Activity): one place for runs that are running now, approvals
  waiting for you and runs finished today, with Allow/Deny directly on the approval card and filter
  chips for all/running/waiting/done.
- Settings → General: new switch „Bildschirm automatisch drehen" (off by default). Off keeps the app
  locked to portrait; on follows device rotation immediately, without a restart.
- Live call: a button at the top of the full-screen call view keeps the screen on for the rest of the call.
  It is off by default and turns off again automatically when the call ends.
- Chat: after a live call ended less than 30 minutes ago, a banner above the transcript offers to
  continue the conversation ("Weiter, wo ihr aufgehört habt") with the call's duration and the
  buttons "Gespräch fortsetzen" and "Neu starten". The call state survives an app restart.
- Chat: side chats now open as a tab strip inside the bot chat - each branch of a conversation
  (session.branch) gets its own tab, so parallel threads stay one tap away.
- Home: a phone button next to the compose button picks a bot and starts a live call in a new chat.
- Android integration: Homie is a share-sheet target for text, links and images (arriving as a draft
  in the bot chat), and a home-screen widget plus a quick-settings tile start a live call for a bot.
- Chat composer: messages typed while an answer is still running are queued, shown above the
  composer and sent one after another instead of being lost.
- Live call: a "Voice output" sheet picks the call voice where the engine has one (Gemini Live,
  Grok Live), and a "Show transcript" switch keeps the spoken lines running under the avatar. With
  gpt-live the voice section stays hidden with a quiet note that the model does not offer it.

### Fixed

- Notifications: an empty default Kanban board no longer triggers an alert, and the notification
  settings now show the live connection status.
- Chat: when the server has no image-upload route, an image attachment falls back to the managed
  file staging instead of failing.

## [1.6.4] - 2026-12-29

### Added

- App drawer → Projects: projects can now be managed in the app. Create and edit a project with name,
  description and color, add, remove and mark its primary folders, and archive or restore it.

### Changed

- Bot profile: the projects row is gone from the bot profile page; projects stay reachable from the app drawer.

### Fixed

- Haptic feedback (Settings → General) now applies app-wide: every tap, button, row, chip, tab, menu,
  sheet, long-press and the back gesture vibrates while the switch is on, and nothing vibrates while
  it is off. Toggling takes effect immediately without a restart.

## [1.6.3] - 2026-12-28

### Changed

- Bot settings: the model page now heads the main model row with a "Main model" label, and each backup model
  picks its reasoning level in the same picker as the main model. A backup entry shows its saved level next
  to the provider, and the main model's own reasoning setting is shared with a backup entry on the same route.
- Bot profile: the section heading above the chat card is gone; the card with "Chats" and "Group chats"
  starts the page directly.

### Fixed

- Chat: switching the voice-live provider in the bot settings is picked up right away - the call sheet shows
  the new engine, and the call starts with it instead of the previous one.

## [1.6.2] - 2026-12-28

### Changed

- Bot settings: the bot profile page is reduced to chats, group chats, projects and the notification switch.
  "Provider" and "Profile" are now single rows that open their own sub-pages - Model, Speech providers and
  Usage on one, Routines, Skills, Memory and Personality on the other.

### Fixed

- The "Set Main Model" sheet offers the reasoning levels inline in the provider/model picker. The levels are
  the ones the server reports for the model, in its order; None is always offered when reasoning can be
  disabled. The chosen level is stored per bot and model, survives a restart, falls back visibly to a valid
  level when the picked model does not offer it, and is sent as the session's reasoning effort.

## [1.6.1] - 2026-12-28

### Added

- Bot settings: a new "Speech providers" page under "Model" picks the speech output (TTS) provider and the
  live voice provider for each bot profile. Unset fields show "Default" and leave the server setting untouched.
- New group: a bot from another saved machine can join while the group is created. The app checks that the
  other machine is reachable first and names the reason when it is not.
- Memory: writes the gateway holds back for review are listed under "Pending changes", with the text before
  and after and a mark for outdated ones. Approve or discard them one by one or all shown ones at once.
- Group chats show when a member on another computer cannot answer: offline, connecting or needs attention, with
  the number of waiting turns. Also shown under that member in "Manage members".

### Fixed

- The profile model picker offers the canonical reasoning levels for models whose provider declares reasoning support
  without an explicit effort list, instead of skipping the reasoning dialog.

## [1.6.0] - 2026-12-28

### Added

- The chat title menu includes a direct route to the bot overview.
- The profile model picker remembers a separate reasoning level for each provider and model on the device.
  New chats use the saved level.

### Fixed

- Push message reconciliation uses the current authentication in gated mode.
- Gateway contract checks include pending admission controls and REST routes registered through `add_api_route`.

## [1.5.4] - 2026-12-27

### Fixed

- "Collapse keyboard after sending" now also applies to voice messages (and to recorded dictation that sends
  itself): the keyboard closes when the clip is sent, instead of staying up.

## [1.5.3] - 2026-12-27

### Fixed

- Live call: a request sent right after the connection was re-opened in the background is no longer reported as failed. The app resumes the chat and sends it once more.

## [1.5.2] - 2026-12-27

### Fixed

- Live voice call in a new, empty chat: a request that needs Hermes now creates the chat and is sent, instead of being dropped silently. If a request cannot be handed over, the voice and a notice say so; if Hermes does not confirm it, they say it may still run.

### Changed

- Home bot menu (long press): the "Routines" entry is removed (routines stay in the bot settings), and "Link to
  profile" is now called "Profile".

## [1.5.1] - 2026-12-27

### Added

- Chat header: a round chat button next to "+" opens the bot's chat list directly.

### Changed

- Apps drawer: the "Models" tile is removed; main and backup models are configured in the bot settings only.
- Bot profile: tapping a bot icon next to the large one selects that bot, like swiping to it.

## [1.5.0] - 2026-12-27

### Added

- Approval cards show the change of a file write as a diff (with the full path, and a note when the middle was left
  out), and say when a suggested job does not need an answer.
- Chat: the context window details show how often the prompt cache was missed or rebuilt in this chat, and which
  reason the last one had.

### Fixed

- Chat: the session usage request (compression badge) no longer gets lost when it is sent before the server has
  announced its route; if the server answers that `session.usage` is unknown, the app asks again as `session.stats`
  (upstream `1dd71afa`).
- Scheduled-job approvals on a Hermes 1.x gateway: the card now shows the job checkboxes, and "Allow" (in the chat and
  from the notification) is accepted. Before, it appeared as a plain command card and the server refused the answer.
- Chat: after a reconnect the missed part of an answer is now replayed instead of reloading the whole history every
  time. On a server that supports it, a large backlog arrives in small pieces, the chat on screen first.
- Chat: when a fallback model answered, the model picker still marks the model you chose.
- Chat: a correction sent while the bot is working is matched with its stored copy by the server's id, so it no longer
  depends on the text being identical.
- Model picker: usage warnings that the server is still loading appear once they are ready.

## [1.4.0] - 2026-12-27

### Added

- Models: each bot can have backup models, added, reordered and removed below the main model. Hermes uses them
  in that order when the main model fails (stored as `fallback_providers` in the bot's configuration on the
  server).

## [1.2.1] - 2026-12-27

### Fixed

- Chat: a message another bot delivers into the chat now shows up as a regular bubble with sender, avatar and full
  text. Before, it was reduced to a terse marker line, so the content was invisible; a message the server delivers
  again after a temporary failure now appears only once.
- Home: after a fresh install the default bot keeps its own icon instead of showing the automatic pack icon when the
  server has assigned an icon on its own.

## [1.3.0] - 2026-12-27

### Changed

- Homie is leaner: one navigation with fewer pages, one theme instead of presets, plain labels instead of the admin
  wording. Settings, bots, skills and routines keep only what a normal user needs; the chat stays as it was.
- Bot messages from another bot arrive as a normal bubble with sender, avatar and full text (also in 1.2.1).

### Removed

- Pet, widgets, profile lock and the SSH tunnel.
- Billing, achievements, vault, files and local model pages, the capabilities hub with plugins, MCP and toolsets, plus
  the remaining admin-only screens.

## Historical notes from before 1.3.0

### Removed

- One view only: the simple/advanced switch is gone; connection and certificates sit in an “Advanced” settings group. Memory, projects, model and usage pages are reduced to the essentials and reached from the bot settings; the old inbox & agents page is removed.
- Connections: the built-in SSH tunnel. A saved connection that used it stays in the list but no longer connects
  until you enter a direct address. Stored SSH passwords, keys and host keys are deleted on the first start.

### Added

- Approvals: scheduled jobs that a bot wants to create or change get their own approval card (Hermes server 1.1.0). A card
  for several jobs lets you pick which ones to allow.
- Chat: messages sent from another device appear while the bot answers, not only after a reload. Finished background
  tasks keep their result after a restart of the app.
- Bot profile: "Character" sets up in two steps how a bot talks: pick one of six templates or keep the current text,
  then adjust answer length, tone, initiative, disagreement and form of address. It replaces "Edit Soul"; the full text
  stays editable. The app only changes its own marked section of `SOUL.md`, asks when the text was changed elsewhere,
  and offers undo after saving. A text that failed to load can no longer be overwritten with an empty one.
- Appearance: "Home screen layout" switches between Normal (large default bot, unchanged default) and Minimal,
  which lists all bots in one list without the large picture and keeps the group chats below. The list keeps a clear
  distance to the buttons at the top.
- Home screen: an inbox button at the top left, with a blue dot while any profile has unread messages. It opens
  a list of all profiles, each marked when it has news; a tap shows that profile's messages. The new pages replace the
  former cron inbox page with its bot strip and filter chips, and the red inbox numbers on the bots.
- Home screen: the long-press menu of a bot has "Mark all as read", which clears all unread chats of that bot.
- Home screen: a long press on the big default bot opens the same menu as on the bots below.

### Changed

- Bots: the accent colour of a new bot is now `#263B50` unless another one is picked; bots without a stored colour use
  it too. The new-bot sheet also offers the free colour choice with hex code.
- Inbox & agents (app drawer): new Material 3 look with bot pills that show unread counts, tabs
  with counters, filter chips with counts, and status pills with icon and text. Without a connection the page says so
  and offers a retry.
- Kanban board rebuilt for phones: one full-width column at a time, switched by swiping or with the status chips.
  Cards carry quick actions (accept, discard, release, unblock), a tap opens a sheet with status, assignee and history,
  a long press selects several tasks, and moves and archiving can be undone where the server allows it.
  Collapsible side-by-side columns are gone.
- Chat text size: new installs start at 1.15× instead of 1.2×; existing installs keep their size. Pinch-to-zoom now
  steps through 0.85×, 1.0×, 1.15×, 1.2×, 1.3× and 1.5×.
- Font: the app starts with Sans Serif, the font of the device, instead of Standard (Inter). Installs that never
  picked another font switch too; Standard stays selectable under Appearance.
- Home screen: the chat preview under the bot names is off by default. A saved choice is kept; installs that never
  touched the switch under Appearance change to off as well.
- New installs start with bubble chat on and the context row above the composer off. Existing installs keep their
  current setting.
- Bots without a photo or a picked icon show the hoodie character on every screen that shows bot icons. The app no
  longer hands out pack icons by itself, and icons it had handed out before are not shown any more; photos and picked
  icons stay. New bots start with the hoodie unless an icon is chosen.
- Apps sheet: the simple view starts with Settings, Profile settings and Kanban; Inbox and Models are now under
  "More Apps". A selection made with the pencil is kept.
- Home screen: no red connection error any more while the app connects after a start or a return from the background.
  A connection that stays down for ten seconds shows as a plain grey line above the bots.
- Push relay: the app no longer suggests a relay address. The field starts empty with an example; existing
  pairings keep their relay.
- App icon: the choices are now three pictures of the hooded character (Bitcoin grey, Bitcoin light, Zipper).
  The hoodie with the orange zipper is the default, also for bots without a photo or a picked icon. An icon
  picked in the settings stays. Glacier, Dusk and Ember are gone; whoever used one of them gets the zipper.
- Group chats: the title pill in the header has even space around the group name and member count.
- Home screen: the profile picker at the top left is gone; the inbox button takes its place. Unread inbox messages show
  only as its dot and as the dots in the profile list behind it: the inbox numbers in the side menu, on the inbox tabs,
  on the bot strip, in the filter chips and in the section headings are removed.
- Bot settings: Skills and Usage are always listed under "Configure bot", no longer only in the advanced settings.
- Advanced view: menu entries that only this view shows carry a thin outline in the filled-button colour.
- "Show context row" moved from Appearance to Chat → Message details and tools; the saved value is kept.
- Top bar: the hamburger icon is replaced by the back arrow on every page; it still leads to the home screen
  and is now announced that way by screen readers.
- Profile accent colour: the hex code next to the preview can be typed or pasted; preview and sliders follow at once.
- Ten new bot icons (Pip, Neko, Spark, Pulse, Kuma, Kiki, Momo, Tobi, Fynn, Lumi) in addition to the existing 18.
- Profile avatars are always round; the avatar shape picker is gone and previously stored shapes are ignored.
- Bot settings: swipe the avatar at the top to move to the next bot on the same page. The neighbours stand
  close beside it, dots show the position, and a failed switch slides back to the previous bot.
- Group chats live on the home screen: a foldable section below the bots opens and deletes them, and the pencil
  sheet creates them through its round group button. The "Group chats" tile is gone from the apps sheet.
- Home screen: a tap on a group hosted by the gateway opens it as a normal group chat; the room view with status,
  members and settings is behind the gear.
- Group chats: hosted rooms are listed by name in their own section next to the group chats and open directly;
  loading, errors and "no hosted rooms" are told apart.
- Models tab: model settings, pinned models and providers use the segmented settings layout (group headers,
  segmented rows, hairline-separated model lists) instead of the old tinted cards; behaviour is unchanged.
- System-Tab (Übersicht) im Segmented-Layout der Einstellungen: Gruppenköpfe, segmentierte Karten, Shell-Hooks als Segmentgruppe; alte Card-/SectionHeader-Bausteine entfernt.

- Home screen: the default bot icon and the bot list avatars sit directly on the screen background
  instead of drawing the profile's chat-bubble colour as a circle behind them.
- Redesign phase 1: the home blue is the primary colour app-wide, teal is only the tertiary accent; Home, chat
  and bot settings share one shell palette in dark and light mode.
- Bot settings use the same segmented list as the settings screen; settings open with a back arrow and sit at
  the bottom of the drawer instead of under "Inspect".
- Spacing follows the 4 dp grid; title and headline line heights match Material 3.
- Accessibility: status colours and outlines meet WCAG contrast in every preset, checked by a unit test.

### Fixed

- Chat: a message another bot sends into a chat shows as its own bubble with sender, avatar and full text, instead of
  a one-line marker without the text. Scheduled output and system notices stay one-line markers.
- Voice notes record through a connected Bluetooth headset.
- Read aloud works with voices that use 22,050 Hz.
- A reply no longer triggers two notifications when push and the live connection both report it.
- A bot no longer shows unread messages from its kanban work. The unread count and the chat lists now follow the
  same rule: runs of kanban workers, tools, scripts, other agents and the scheduler are in neither.
- Unread markers only count chats you can read: runs started by scripts, by other agents or by the scheduler no longer
  raise the number on a bot, mark rows in the chat lists or count in the widget, and they no longer push older unread
  chats out of the count.
- GPT-Live calls no longer lose a spoken request: a delegation waits until your words have settled, and a
  request the voice only promised out loud is recovered instead of never reaching Hermes. An empty
  delegation now says it was not understood instead of being dropped silently.
- A "thanks" or a status question during a GPT-Live call no longer starts a new task or cuts the answer off,
  and requests are still recovered after the first task of a call has finished.
- German voice commands are recognised for stopping the call, status questions and "Ja, mach ich" style promises.

### Removed

- **Color themes. Homie has one theme with System, Light and Dark.** The presets (Monochrome, Gruvbox, Catppuccin,
  AMOLED, Nord, Garnet, Custom), the own app accent and background and the wallpaper colors ("Dynamic colors") are
  gone. After the update the app shows the Homie theme; Light/Dark, font, text size, bubble style, app icon and the
  color of each bot stay as they were.
- The pet companion: the pet in the chat, its settings, the gallery and creating new pets. `/pet` and `/hatch` now
  answer that they are not supported on mobile. Bots that use a pet as their picture keep it; new pictures come from a
  photo or an icon. Saved pet settings and cached pet images are deleted on the first start.
- The home-screen widgets (new chat, session activity, token usage, daily activity, system stats). Widgets that are
  already placed stop working with the update. App shortcuts, launcher icons and the quick settings tile stay.
- **The profile lock. If a phone was locked to one profile, all profiles are open again after the update, without a PIN,
  and they send notifications again.** The saved PIN is deleted. To protect Homie itself, turn on the app lock under
  Settings → Security & privacy; it is unchanged.
- The 2026 year in review, with its settings row and share card.
- The "Support Homie" row in the settings. The project link stays in the update and "What's new" dialogs.
- Unreachable code: the old navigation drawer, the former bots, connect and language pages, and the free-tier notices.
- Release APKs contain only `arm64-v8a` libraries. 32-bit and x86 devices are no longer supported.

## [1.0.2] – 2026-12-14

- Choose a profile photo when creating a bot.
- Keep the existing photo visible in the editor and preserve it when saving other profile changes.
- Update the Gradle wrapper to 9.9.4.

## [1.0.1] – 2026-12-14

- Message menu (copy / select text) stays clear of the bot name and the composer
- Bot photos on the home screen are always round
- Repository links point at the new owner `0x21sh`

## [1.0.0] – 2026-12-14

First release as **Homie**. The app was renamed from Hermes 0x21, with a new app ID (`co.homie.app`), a new
repository (`0x21co/homie`) and new release file names. It installs next to the old app and does not update it;
version numbers start again at 1.0.

What's new since 5.1.0:

- Gemini Live voice calls with mute and barge-in
- Calls keep running with the screen off
- Haptics on taps, menus and bots
- Swipe left to delete in the Cron Inbox
- Floating chat header, text fades behind it
- Share from any app straight into a bot
- "Call ended" closes on hang-up
- Tap a message to copy or select
- Text 1.2x larger, grouped tool calls, compact activity
- New look: lighter greys, rounder menu corners

## [5.1.5] – 2026-12-14

### Added

- **Tap menu on messages.** Tapping a message offers "Copy message" and "Select text".
- **Bubble color from the bot profile.** Your own chat bubbles use the color picked in the bot profile.

### Fixed

- **Cold start on Home.** Bot photos and the last bot list are kept on disk, so the big logo and the rows show at
  once after the app is restarted. A failed photo lookup keeps the cached photo.

## [5.1.4] – 2026-12-13

### Fixed

- **Photo replaces the icon.** An uploaded bot photo now wins over the pack icon everywhere, and the chat header no
  longer flashes the stock icon while the photo loads during the home/chat transition.

### Changed

- **Haptic click on the call button.** The voice call button in the chat composer gives the same short click as the
  other buttons.

## [5.1.3] – 2026-12-13

### Fixed

- **Voice call banner.** After a normal hang-up or stop phrase the "Call ended" window closes at once. Failures still
  keep it up to explain what went wrong. The conversation still lands in the chat.

### Changed

- **Comfort settings are the default.** Chat text at 1.2x, grouped tool calls, compact chat activity and dynamic colors
  are on for new installs, and the login button that enabled them is gone. Existing installs keep their settings.

## [5.1.2] – 2026-12-13

### Fixed

- **Sharing into a bot, second part.** The share picker closed itself while it was still opening the bot's chat, which
  cancelled the step and left the app on the home screen. The chat now opens first, then the content is handed over.
- **Home logo flicker.** Returning to the home screen no longer shows the stock logo before the uploaded bot photo;
  photos are kept for the session, and the centre logo stays empty until the photo lookup finishes.
- **Voice calls in standby.** A running call keeps the gateway connection open, so the voice agent can still hand tasks
  to the chat while the screen is off.

### Changed

- **Home and chat look.** Chips, the search field and the inbox/+ buttons use a lighter gray; menus have larger
  rounded corners and the chat overflow menu sits lower.

## [5.1.1] – 2026-12-13

### Fixed

- **Sharing into a bot.** After picking a bot in the share picker, its chat now opens and the shared content lands in
  the composer. Before, the app ended up on the home screen and nothing was posted.

## [5.1.0] – 2026-12-13

### Added

- **Gemini Live voice calls.** Talk to an agent hands-free from the chat. A call pill in the composer starts and ends
  the call, shows the live transcript, and supports mute and barge-in (speaking interrupts the reply). The call keeps
  the microphone open with the screen off through a foreground service of type `microphone`. Configure it under
  **Settings → Voice call**. The app never holds a vendor API key: the Hermes server mints a single-use token per call.
  Requires a Hermes server that exposes the `api/audio/voice-live/*` routes.
- **Swipe to delete in the Cron Inbox.** Swipe an item to the left to delete it. Running items show feedback instead of
  being removed.
- **Haptic feedback** on taps, menus, home bots and Bot Settings (switchable under Settings → General).
- **Floating chat header.** The header floats above the conversation, and chat text fades out behind it while you scroll.

### Changed

- Merged upstream Hermes Mobile 5.0.1 (widget sizing and session picker fixes, Custom theme integrated into the theme
  presets, extended gateway contract checks). The gateway contract snapshot now uses upstream's REST route list.
- The app's own name replaces "Hermes Mobile" in all screens and strings. The support button now opens this project's
  GitHub page, and the About page, privacy policy, security policy and store text point to this repository.
- New strings of this fork are translated into Arabic, Chinese (Simplified and Traditional), English, French, German,
  Indonesian, Italian, Japanese, Korean, Lithuanian, Portuguese (Brazil), Russian and Spanish.
- Internal: the home screen code was renamed from `ui/grok` to `ui/home`.
- The model picker stays between *Attach* and *Voice call* in the composer.
- Dependency updates: Coil 3.7.0 (Kotlin stays on 2.4.21, the version upstream uses and CodeQL supports).
- Debug builds can be installed over the release app (`-PinstallOverRelease=true`), and release candidates build on
  `release/**` branches for quick on-device testing.

### Fixed

- Creating a group chat sent incomplete member rows.
- The chat froze after scrolling up during a running answer.
- The Cron Inbox delete button and the feedback for running items.
- Gemini Live UI paths now go through the guarded wrappers, and the call engine compiles cleanly on all variants.

## [5.0.x] – 2026-12-12

### Added

- **Share into Hermes with a bot picker.** Sharing text or files from another app lets you choose the target agent.
  The picker respects the app lock (#1604).
- **Chats waiting for a reply** appear in the Cron Inbox.
- **Group chats** moved to an icon in the bottom bar of the home screen.
- **Bot Settings** now also consolidates profile and group navigation.
- Merge of upstream Hermes Mobile 5.0.0.

### Changed

- The model picker lives in the composer toolbar. The chat header shows only the bot, and **Bot Settings** is back in
  the overflow menu.
- Locked navigation is preserved while the app lock is active, and the bot name takes priority over other header items.

### Fixed

- Launcher shortcuts resolve to the correct app variant (#1602).
- The share picker is localized for Arabic.
- The chat list stays available inside Bot Settings.

## [4.6.1] – 2026-12-11

### Home, agents and search

- **New home screen.** The default agent is shown large in the centre. Other agents follow with a message preview and
  the time of their last activity. Tapping one opens its most recently used chat (not the pinned one). **+** creates an
  agent.
- **Agent icons.** 18 motifs in three sets can be assigned permanently. The avatar editor also accepts your own photos
  and pet avatars. Small icons on the home screen tilt and blink now and then. The large default image and the round
  header icons stay still.
- **Activity at a glance.** Three pulsing dots show that an agent is working, replacing the earlier avatar glow.
- **Chat search.** The bottom search bar searches the chats of all accessible agents on the server, showing up to five
  matches per agent with a text snippet. Full histories are never loaded onto the phone.
- **Cron Inbox on home.** An orange dot marks unread results across the agents of the current connection. The agent
  name in the inbox switches the profile. Entries belong to their agent profile.

### Bot Settings and chat menu

- **Bot Settings** in the chat overflow menu: **Chats** (up to 25 recent conversations), **Routines** (the agent's
  schedules) and **Skills** (its profile's skills). Failed bot saves are now reported instead of swallowed.
- **Advanced settings** groups in-chat search, timeline, session integrations, chat export, chat management, *Keep
  screen on* and *Stay connected in background*. Switching connection stays on the first menu level.
- Switch between an agent's chats from the overflow menu.

### Reading, writing and dictation

- **New chat look.** Dark styling, solid blue user bubbles and a more compact composer carry the home screen style into
  the chat. The model can be selected directly in the chat, per bot.
- **Finer text size.** **Settings → Chat → Reading & typography** adjusts the size in small steps (1.0×, 1.1×, 1.2×,
  1.3× and between).
- **Compact chat activity.** An optional switch hides thinking and routine tool steps. Questions and approvals stay
  visible. Successful terminal and code output collapses after it finishes, in both views.
- **Send dictation automatically.** An optional switch (Settings → Chat → Input & streaming) sends finished microphone
  text right away when the composer is empty. It is off by default.
- Comfort settings are available on the sign-in screen.

### Performance and reliability

- Smoother chat switching, loading and scrolling during streaming; fewer recompositions on unrelated state changes.
- Optional RPC errors from older servers (`session.usage`, context breakdown) stay quiet instead of surfacing.
- Fixed: image uploads failing because of an inverted bounds check on image references.
- Fixed: tapping outside the navigation drawer now closes it.
- Fixed: the text selection toolbar leaked `MainActivity`.
- Fixed: bot icons are restored after the gateway starts.

### Distribution

- The app is named **Hermes 0x21**, uses the package `co.hermes0x21.mobile` and its own launcher icon. It installs next
  to Hermes Mobile; both keep separate connections and settings. The in-app update check follows this repository's
  releases.
- Removed the Play testing banner and the previous Grok-style chat entrance.

[5.1.4]: https://github.com/0x21co/hermes-mobile/releases/tag/v5.1.4
[5.1.3]: https://github.com/0x21co/hermes-mobile/releases/tag/v5.1.3
[5.1.2]: https://github.com/0x21co/hermes-mobile/releases/tag/v5.1.2
[5.1.1]: https://github.com/0x21co/hermes-mobile/releases/tag/v5.1.1
[5.1.0]: https://github.com/0x21co/hermes-mobile/releases/tag/v5.1.0
