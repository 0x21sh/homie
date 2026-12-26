# Homie

**Your bots. Your Homies.**

Homie is a native Android app for chatting with and managing your self-hosted Hermes agents. Open the latest chat with an agent, search across conversations, check scheduled results, or manage the server from your phone. The app connects to a compatible Hermes Agent gateway and runs alongside upstream Hermes Mobile with its own connections and settings. [Hermes Agent](https://github.com/NousResearch/hermes-agent) · [Upstream Hermes Mobile](https://github.com/Hy4ri/hermes-mobile)

[Features](#features) · [Screenshots](#screenshots) · [Getting started](#getting-started) · [Build from source](#build-from-source) · [Changelog](CHANGELOG.md)

<p align="center">
  <img src="docs/screenshots/readme-1.0.19/home.png" width="360" alt="Homie home screen with the default agent at work, four more agents and a group chat" />
</p>

## Features

### Agents and conversations

- **Agent home.** The default agent has a fixed portrait above the other agents and, if switched on under Appearance, their recent chat previews. Tap an agent to reopen its most recently used chat or use **+** to create an agent. Three animated dots show which agents are working.
- **Avatars and identity.** Pick from 18 built-in icons in three sets, upload a photo, or select a Pet avatar. Small home icons occasionally tilt and blink. The default portrait and the round icons in chat headers stay still.
- **Search across chats.** Use the home search field to find message content across accessible agents. It shows up to five results per agent with excerpts and opens the corresponding chat. The search uses the server index.
- **Bot Settings.** Open a chat’s three-dot menu to revisit up to 25 recent chats or manage that agent’s routines and skills. **Advanced settings** groups in-chat search, the timeline, session integrations, Markdown export, chat management, and screen and background connection controls.
- **Conversation organization.** Browse session history and projects or use hosted group chats with multiple agents. Android launcher shortcuts can open a new chat, history, or recent conversations on supported launchers.

### Reading, writing, and voice

- **Streaming chat.** Follow replies as they arrive, attach files or photos, use an in-chat Pet companion, and select the model or reasoning level from the composer where the server supports it. The app keeps local chat history and drafts and supports replies from Android notifications.
- **Compact chat activity.** Optionally hide reasoning and routine tool rows while keeping progress dots, questions, and approval requests visible. Open **Settings → Chat → Message Details & Tools** to enable it.
- **Chat text size.** Adjust the transcript in small increments such as 1.0×, 1.1×, and 1.2× under **Settings → Chat → Reading & Typography**. Pinch-to-zoom is also available.
- **Live Voice calls.** Start a hands-free call from the chat composer. Your Hermes server brokers the call and issues a single-use grant, so the app stores no vendor key. This needs a Hermes Agent version that serves the `api/audio/voice-live` routes and a configured voice engine on the server. Audio goes to the engine's provider while a call runs. See the [privacy policy](docs/privacy.html).
- **Voice input.** Use the app microphone to dictate text or hold it to record a voice note for server transcription. **Settings → Chat → Input & Streaming → Send dictation automatically** can send a finished dictation directly when the composer is empty and has no attachments. The option starts off.

### Routines and server management

- **Cron Inbox.** An orange dot on the home screen’s inbox icon signals unread routine results across agents on the current connection. Open the inbox and tap the agent name to switch profiles. The selector shows unread counts by agent. Routine completion notifications are available while the app stays connected in the background.
- **Automations and work.** Schedule and edit routines, manage webhooks, and track work on Kanban boards.
- **Agent configuration.** Manage profiles, memory, skills and their hub, plugins, toolsets, account connectors, models, providers, environment keys, channels, and device pairing.
- **Server inspection.** Browse files, follow logs, inspect gateway and system status, and view usage analytics and achievements. Billing is available where supported by the build and server.

### Android and connectivity

- Save multiple server connections, switch between them, and protect access with app or profile locks. Connection options include SSH tunnels, TLS and client certificates, and custom headers.
- Choose from seven theme presets or use Android dynamic colors on supported devices. Wider layouts can show a persistent sidebar next to the chat. Server-backed features depend on the gateway version, active profile, and configured providers.

## Screenshots

The gallery shows Homie **1.0.19** in the dark theme. The home screen in full:

<p align="center">
  <img src="docs/screenshots/readme-1.0.19/home-current.png" width="280" alt="Homie home screen with the 0x21 portrait, four agents including a Cody unread badge, and the bottom search bar" />
</p>

### Home and apps

| Home | Collapsed groups | Working agent | Bot quick menu |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/readme-1.0.19/home-groups.png" width="200" alt="Home screen with four agents and an expanded group chat section" /> | <img src="docs/screenshots/readme-1.0.19/home-groups-collapsed.png" width="200" alt="Home screen with the group chat section collapsed" /> | <img src="docs/screenshots/readme-1.0.19/home-working.png" width="200" alt="Home screen with an activity ring around a working agent and a red inbox dot" /> | <img src="docs/screenshots/readme-1.0.19/bot-quick-menu.png" width="200" alt="Long-press menu of an agent with new session, sessions, routines, pin and hide" /> |

| Apps, simple view | All apps |
| :---: | :---: |
| <img src="docs/screenshots/readme-1.0.19/apps-simple.png" width="200" alt="App overview in the simple view with Inbox, Settings and Kanban" /> | <img src="docs/screenshots/readme-1.0.19/apps.png" width="200" alt="App overview with the expanded More Apps section" /> |

### Chats and groups

| New message | New group | Group chat | Chat |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/readme-1.0.19/new-message.png" width="200" alt="New message sheet listing the available agents" /> | <img src="docs/screenshots/readme-1.0.19/new-group.png" width="200" alt="New group sheet with three agents selected and a group name" /> | <img src="docs/screenshots/readme-1.0.19/group-chat.png" width="200" alt="Group chat with replies from two agents" /> | <img src="docs/screenshots/readme-1.0.19/chat.png" width="200" alt="Chat with an agent showing a formatted routine report" /> |

| Message actions |
| :---: |
| <img src="docs/screenshots/readme-1.0.19/message-actions.png" width="200" alt="Long-press menu of a message with reactions, reply, mark as unread and copy" /> |

### Inbox

| New results | All read | Cost report |
| :---: | :---: | :---: |
| <img src="docs/screenshots/readme-1.0.19/inbox.png" width="200" alt="Inbox listing every agent with a red dot for new results" /> | <img src="docs/screenshots/readme-1.0.19/inbox-read.png" width="200" alt="Inbox listing every agent without unread results" /> | <img src="docs/screenshots/readme-1.0.19/inbox-cost-report.png" width="200" alt="Inbox of one agent with an unread daily cost report" /> |

### Bots and settings

| Bot settings | Profile | Bot editor | Bot icons |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/readme-1.0.19/bot-settings.png" width="200" alt="Bot settings with the agent carousel, chats and configuration" /> | <img src="docs/screenshots/readme-1.0.19/profile.png" width="200" alt="Agent profile with model, provider, skills and server path" /> | <img src="docs/screenshots/readme-1.0.19/bot-editor.png" width="200" alt="Bot editor with profile picture, general details and accent color" /> | <img src="docs/screenshots/readme-1.0.19/bot-icons.png" width="200" alt="Icon picker with the new bot icons" /> |

| Settings | Appearance | Fonts and bubbles | Chat settings |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/readme-1.0.19/settings.png" width="200" alt="Settings overview with appearance, chat, notifications and security" /> | <img src="docs/screenshots/readme-1.0.19/appearance.png" width="200" alt="Appearance settings with Advanced features, theme, dynamic colors and font family" /> | <img src="docs/screenshots/readme-1.0.19/appearance-fonts.png" width="200" alt="Font family, message bubble, keyboard and app icon options" /> | <img src="docs/screenshots/readme-1.0.19/chat-settings.png" width="200" alt="Chat settings with prompt suggestions, dictation and font size" /> |

## Getting started

1. **Install Homie.** It runs on Android 8.0 and newer. Check GitHub for published APKs or build a local APK using the steps below. [GitHub Releases](https://github.com/0x21sh/homie/releases) · [Build from source](#build-from-source)
2. **Prepare the Hermes host.** Use the gateway Webapp on current Hermes Agent installs and configure sign-in for access from your phone. Existing installs that still serve the legacy dashboard can use their configured dashboard URL. [Webapp authentication](https://hermesagent.com/docs/user-guide/features/webapp-auth) · [Legacy dashboard guide](https://hermesagent.com/docs/user-guide/features/web-dashboard)
3. **Connect from Android.** Open Homie, choose **Sign in**, and enter the server URL with its port, if required. Follow the sign-in flow offered by the server. Use HTTPS for remote connections and limit plain HTTP to a trusted local network. [Connection guide](https://github.com/Hy4ri/hermes-mobile/wiki/Connecting-to-Hermes)

New installs start with a chat text size of **1.15×**, the **Sans Serif** font, and with **Group consecutive tool calls**, **Compact chat activity**, and **Dynamic colors** turned on. You can adjust the settings individually under **Settings → Chat** and **Settings → Appearance**.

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
