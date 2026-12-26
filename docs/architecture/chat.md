# Chat-Architektur & Zerlegungsplan (`t_3eda44bd`)

Stand: Commit `3a1c5e08` (nach `t_d1527351`, Branch `refactor/slim-09-chat`).

## 1. Ist-Zustand (neu gemessen)

- `ui/chat/`: **205 Dateien**, **58.622 Zeilen**
- `ChatViewModel.kt`: **10.378 Zeilen**, **287 Methoden** (davon 297 `fun`-Deklarationen inkl. lokaler/verschachtelter)
  - `AuthManager`-Referenzen: **75**
  - `HermesWsClient`-Referenzen: **19**
  - Pauschale `catch`-Blöcke (`Exception`/`Throwable`): **80**
- Bereits herausgelöste Delegates (Stand vor diesem Ticket):
  - `ChatConnectorsDelegate.kt` (942 Zeilen)
  - `ChatModelSwitchDelegate.kt` (905 Zeilen)
  - `ChatVoiceLiveDelegate.kt` (730 Zeilen)
  - `ChatClarifyDelegate.kt` (503 Zeilen)
  - `ChatCredentialPromptsDelegate.kt` (457 Zeilen)
  - `ChatSubagentsDelegate.kt` (446 Zeilen)
  - `ChatApprovalsDelegate.kt` (424 Zeilen)
  - `ChatConnectionOperationDelegate.kt` (310 Zeilen)
  - `ChatSessionControlDelegate.kt` (237 Zeilen)
  - `ChatSearchDelegate.kt` (234 Zeilen)
  - `ChatMediaDelegate.kt` (224 Zeilen)
  - `ChatProcessesDelegate.kt` (112 Zeilen)
  - `ChatAttachmentsDelegate.kt` (77 Zeilen)
- Weitere große Dateien in `ui/chat/`:
  - `ChatWsEventReducer.kt` (2.010 Zeilen)
  - `ChatScreen.kt` (1.755 Zeilen)
  - `ChatTranscriptMerge.kt` (983 Zeilen)

## 2. Leitplanken

- **Reiner Umbau:** Das Verhalten ändert sich nicht.
- **Eine Quelle der Wahrheit:** `ChatUiState` bleibt im `ChatViewModel` (über `_uiState`).
- **Keine globalen Singletons in neuen Delegates:** Auth, API-Aufrufe und WebSocket werden per Konstruktor/Callback übergeben. Kein DI-Framework.
- **Coroutine-Abbruch:** In bewegten Teilen `catch (e: CancellationException) { throw e }` beachten.
- **Tests:** `ChatViewModelTest` bleibt ohne entfernte Fälle; nach jedem Schritt laufen die Chat-Tests.

## 3. Geplante Schnitte (Reihenfolge: wenig verflochten → stark verflochten)

| Schritt | Neuer Delegate | Inhalt (aus `ChatViewModel.kt`) | Ungefähre Größe | Risiko |
|---|---|---|---:|---|
| 1 | `ChatAccountUsageDelegate.kt` | `fetchAccountUsage`, `refreshAccountUsage`, `cancelAccountUsageRefresh`, `fetchContextUsage`, `fetchSessionDetailBreakdown` (Kontext- und Nutzungsabfrage) | ~900 Zeilen | niedrig |
| 2 | `ChatHistoryDelegate.kt` | `loadTimelinePage`, `jumpToTimelineEntry`, `mergeHistoryPage`, `readCachedPage`, `loadCachedMessages`, `loadSessionMessages`, `persistHistoryPage`, `loadOlderMessages`, `syncCurrentSession`, `fetchServerMessageCount`, `fetchMessagePage` | ~1.000 Zeilen | mittel |
| 3 | `ChatSlashCommandsDelegate.kt` | `handleSlashCommand`, `handleQueueCommand`, `handleReasoningSlashCommand`, `handleSteerCommand`, `handleBackgroundCommand`, `handleReloadMcpCommand`, `handleRollbackCommand`, `handleAgentsCommand`, `compressSession`, `applyCompressedHistory`, `handleCompressionResult`, `handlePrefillResult`, `submitSideQuestion` | ~1.000 Zeilen | mittel |
| 4 | `ChatSendQueueDelegate.kt` | `startPendingSendReservationDrain`, `processPendingSendReservation`, `drainPendingQueue`, `stageQueuedAttachments`, `acknowledgePendingSend`, `sendPendingInNewConversation`, `queueRecoveredSend`, `sendQueuedNow`, `sendMessage`, `dispatchPrompt`, `dispatchViaRpc`, `submitPrompt` | ~1.300 Zeilen | hoch |
| 5 | `ChatSessionLifecycleDelegate.kt` | `switchSession`, `resetSessionState`, `resumeSession`, `recoverGoneSession`, `handleSessionReclaimed`, `handleResumeFailure`, `createNewSession`, `sendSessionCreate`, `moveSessionToProject`, `abandonConnectionBrowser` | ~800 Zeilen | hoch |
| 6 | Streaming / RPC-Dispatch | `connectWebSocket`, `handleGatewayReady`, `handleWsEvent`, `handleServerRequest`, `handleRpcResult`, `handleRpcError`, `handleSessionInfo` | ~1.400 Zeilen | sehr hoch (zuletzt) |

## 4. Bewusstes Stopp-Kriterium

Falls ein Schritt beim Umbau unverhältnismäßig viele State-Kopplungen oder Test-Anpassungen erzwingt, wird vorher sauber angehalten, der erreichte Stand grün abgeschlossen und der Rest als eigenes Follow-up-Ticket vorgeschlagen.
