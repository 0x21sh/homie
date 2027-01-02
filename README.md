# Homie

**Your bots. Your Homies.**

Homie is a native Android app for chatting with and managing your self-hosted Hermes agents. Open the latest chat with an agent, search across conversations, check scheduled results, or manage the server from your phone. The app connects to a compatible Hermes Agent gateway and runs alongside upstream Hermes Mobile with its own connections and settings. [Hermes Agent](https://github.com/NousResearch/hermes-agent) · [Upstream Hermes Mobile](https://github.com/Hy4ri/hermes-mobile)

[Features](#features) · [Screenshots](#screenshots) · [Getting started](#getting-started) · [Build from source](#build-from-source) · [Changelog](CHANGELOG.md)

<p align="center">
  <img src="docs/screenshots/readme-1.6.21/home.png" alt="Halo home with the main agent and an unread inbox indicator" width="320">
</p>

## Features

### Agents and conversations

- **Agent home.** The default agent has a fixed portrait above the other agents and, if switched on under Appearance, their recent chat previews. Tap an agent to reopen its most recently used chat or use **+** to create an agent. Three animated dots show which agents are working.
- **Avatars and identity.** Pick from 18 built-in icons in three sets or upload a photo. Small home icons occasionally tilt and blink. The default portrait and the round icons in chat headers stay still.
- **Search across chats.** Use the home search field to find message content across accessible agents. It shows up to five results per agent with excerpts and opens the corresponding chat. The search uses the server index.
- **Bot Settings.** Open a chat’s three-dot menu to revisit up to 25 recent chats or manage that agent’s routines and skills. **Advanced settings** groups in-chat search, the timeline, session integrations, Markdown export, chat management, and screen and background connection controls.
- **Conversation organization.** Browse session history and projects or use hosted group chats with multiple agents. Android launcher shortcuts can open a new chat, history, or recent conversations on supported launchers.

### Reading, writing, and voice

- **Streaming chat.** Follow replies as they arrive, attach files or photos, and select the model or reasoning level from the composer where the server supports it. The app keeps local chat history and drafts and supports replies from Android notifications.
- **Compact chat activity.** Optionally hide reasoning and routine tool rows while keeping progress dots, questions, and approval requests visible. Open **Settings → Chat → Message Details & Tools** to enable it.
- **Chat text size.** Adjust the transcript in small increments such as 1.0×, 1.1×, and 1.2× under **Settings → Chat → Reading & Typography**. Pinch-to-zoom is also available.
- **Live Voice calls.** Start a hands-free call from the chat composer. Your Hermes server brokers the call and issues a single-use grant, so the app stores no vendor key. This needs a Hermes Agent version that serves the `api/audio/voice-live` routes and a configured voice engine on the server. Audio goes to the engine's provider while a call runs. See the [privacy policy](docs/privacy.html).
- **Voice input.** Use the app microphone to dictate text or hold it to record a voice note for server transcription. **Settings → Chat → Input & Streaming → Send dictation automatically** can send a finished dictation directly when the composer is empty and has no attachments. The option starts off.

### Routines and server management

- **Cron Inbox.** A dot on the home screen’s inbox icon signals unread routine results across agents on the current connection. Open the inbox and tap the agent name to switch profiles. The selector shows unread counts by agent. Routine completion notifications are available while the app stays connected in the background.
- **T3 Code.** With the `homie-tickets` plugin, open a ticket, assign it to yourself or hand it to an agent, and merge a ready pull request from your phone.
- **Automations and work.** Describe a routine in one sentence, edit its schedule, or track work on a Kanban board.
- **Agent configuration.** Choose models, skills, memory and speech providers for each agent. Configure provider credentials on the server.
- **Usage.** View usage analytics.

### Android and connectivity

- Save multiple server connections, switch between them, and protect access with an app lock. Connection options include TLS and client certificates, and custom headers.
- Choose Halo or Orbit in light or dark mode, following the system if you like. Server-backed features depend on the gateway version, active profile, and configured providers.

## Screenshots

Homie **1.6.21** on Android. Select a screenshot to see it at full size.

### T3 Code

| App drawer | Tickets | Agent handoff |
| --- | --- | --- |
| <img src="docs/screenshots/readme-1.6.21/apps.png" alt="App drawer with the T3 Code shortcut" width="208"> | <img src="docs/screenshots/readme-1.6.21/tickets.png" alt="T3 Code tickets grouped by status" width="208"> | <img src="docs/screenshots/readme-1.6.21/ticket.png" alt="Ticket #247 with Assign to me and Hand to agent actions" width="208"> |

### Agents and groups

| Orbit home | New room | Inbox |
| --- | --- | --- |
| <img src="docs/screenshots/readme-1.6.21/orbit.png" alt="Orbit home with a three-agent group" width="208"> | <img src="docs/screenshots/readme-1.6.21/room.png" alt="Creating a room with three agents" width="208"> | <img src="docs/screenshots/readme-1.6.21/inbox.png" alt="Inbox with an unread result for Alfred" width="208"> |

### Agent settings

| Profile | Routines | Skills |
| --- | --- | --- |
| <img src="docs/screenshots/readme-1.6.21/profile.png" alt="Agent profile with routines and notification controls" width="208"> | <img src="docs/screenshots/readme-1.6.21/routines.png" alt="Creating a routine from a sentence" width="208"> | <img src="docs/screenshots/readme-1.6.21/skills.png" alt="Agent skills and enable switches" width="208"> |

### Chat and appearance

| Tool grouping | Text size | Appearance |
| --- | --- | --- |
| <img src="docs/screenshots/readme-1.6.21/chat.png" alt="Chat settings for grouping tool outputs and reasoning" width="208"> | <img src="docs/screenshots/readme-1.6.21/type.png" alt="Chat font size and message preview" width="208"> | <img src="docs/screenshots/readme-1.6.21/appearance.png" alt="Halo and Orbit designs, theme and font choices" width="208"> |

### Models and memory

| Model picker | Memory | Speech settings |
| --- | --- | --- |
| <img src="docs/screenshots/readme-1.6.21/models.png" alt="Model picker and reasoning effort" width="208"> | <img src="docs/screenshots/readme-1.6.21/memory.png" alt="Memory provider for an agent" width="208"> | <img src="docs/screenshots/readme-1.6.21/speech.png" alt="Speech recognition and voice provider settings" width="208"> |

### Voice

| Dictation | Live providers | Live call |
| --- | --- | --- |
| <img src="docs/screenshots/readme-1.6.21/stt.png" alt="Speech recognition provider choices" width="208"> | <img src="docs/screenshots/readme-1.6.21/voice.png" alt="Live voice provider selection" width="208"> | <img src="docs/screenshots/readme-1.6.21/call.png" alt="Live voice call with the main agent" width="208"> |

## Getting started

1. **Install Homie.** It runs on Android 8.0 and newer. Check GitHub for published APKs or build a local APK using the steps below. [GitHub Releases](https://github.com/0x21sh/homie/releases) · [Build from source](#build-from-source)
2. **Prepare the Hermes host.** Use the gateway Webapp on current Hermes Agent installs and configure sign-in for access from your phone. Existing installs that still serve the legacy dashboard can use their configured dashboard URL. [Webapp authentication](https://hermesagent.com/docs/user-guide/features/webapp-auth) · [Legacy dashboard guide](https://hermesagent.com/docs/user-guide/features/web-dashboard)
3. **Connect from Android.** Open Homie, choose **Sign in**, and enter the server URL with its port, if required. Follow the sign-in flow offered by the server. Use HTTPS for remote connections and limit plain HTTP to a trusted local network. [Connection guide](https://github.com/Hy4ri/hermes-mobile/wiki/Connecting-to-Hermes)

New installs start with a chat text size of **1.15×**, the **Sans Serif** font, and with **Group consecutive tool calls** and **Compact chat activity** turned on. You can adjust the settings individually under **Settings → Chat** and **Settings → Appearance**.

The release app uses the Android package `co.homie.app`. The standard debug build uses `co.homie.app.dev` and keeps its settings separate.

## Build from source

The app is built with Kotlin, Jetpack Compose, Material 3, and Room. Use JDK 21, the Android SDK 37.1 platform, and Android Build Tools 37.0.0. Set `ANDROID_HOME` to the SDK location or configure it through Android Studio.

```sh
git clone https://github.com/0x21sh/homie.git
cd homie
./gradlew assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Build and release verification are documented in the repository. [Build and test commands](AGENTS.md#build--test-commands) · [Release workflow](AGENTS.md#releasing-githubworkflowsreleaseyml)

## Contributing

See the [contribution guide](CONTRIBUTING.md) for pull requests and checks, the [design system](DESIGN.md) for UI changes, and the [changelog](CHANGELOG.md) for the differences from upstream Hermes Mobile. Security issues go through [SECURITY.md](SECURITY.md).

## Credits and license

Homie is independently maintained by 0x21sh. It builds on Hermes Mobile by M57 (Hy4ri) and connects to Hermes Agent by Nous Research. [Upstream Hermes Mobile](https://github.com/Hy4ri/hermes-mobile) · [Hermes Agent](https://github.com/NousResearch/hermes-agent)

Homie is not affiliated with, endorsed by, or sponsored by Nous Research or Google. "Hermes" and "Gemini" are names of their respective owners and are used only to describe compatibility.

Copyright © 2026 0x21sh. Portions copyright © 2026 M57 (Hy4ri). Licensed under the [Apache License 2.0](LICENSE). See [NOTICE](NOTICE) for attribution and a statement of changes, and [THIRD_PARTY.md](THIRD_PARTY.md) for bundled components.