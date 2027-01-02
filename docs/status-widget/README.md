# Homie Status

The mockup below illustrates the original design. The shipped layout uses stacked counts at every size and one tap target for Activity. Wide cards enlarge the counts. Tall, wide cards add an explicit action label. The sample lives only in memory and resets on process restart.

Add **Homie Status** as a separate launcher widget. Like the [Pixel battery widget](https://support.google.com/pixelphone/answer/2819525?hl=en), it groups several readings in a single glanceable card. Homie also needs a visible sample time because its gateway can be unreachable.

![Small empty, medium pending and large offline Android widgets](concept.png)

### Interaction and layout

- Small (roughly 2×2) stacks pending and running counts. Tap anywhere for Activity.
- Medium (4×2) enlarges both counts. Large (4×3) adds Open activity. Routine timing is omitted.
- Use actual launcher bounds on resize. Fall back to the stacked layout at large font scales. Use rounded Material surfaces, day/night resources, 4.5:1 text contrast, 48 dp targets and localized TalkBack descriptions including freshness and destination. Use 99+ for overflow.
- Home screen only. A tap opens the normal MainActivity flow. Require device unlock, app unlock, sign-in and network admission before consuming the destination once via NavigationController.navigateTo(ActivityScreen). Cancel discards the destination. No approval actions. Launcher snapshots can persist while locked, so even accessibility labels and intents must contain no names, titles, commands, IDs or message text.

### Data and feasibility

At dc540538, under app/src/main/java/com/m57/hermescontrol/:

- [widget/LiveCallWidgetProvider.kt](https://github.com/0x21sh/homie/blob/dc540538/app/src/main/java/com/m57/hermescontrol/widget/LiveCallWidgetProvider.kt) uses LiveCallWidgets.views and RemoteViews. Register a sibling receiver with separate metadata and pending intents in [app/src/main/AndroidManifest.xml](https://github.com/0x21sh/homie/blob/dc540538/app/src/main/AndroidManifest.xml#L188). Keep the call launcher unchanged.
- [ui/activity/ActivityFeedEffect.kt](https://github.com/0x21sh/homie/blob/dc540538/app/src/main/java/com/m57/hermescontrol/ui/activity/ActivityFeedEffect.kt) loads data in rememberActivityFeed while the UI is active. [ui/activity/ActivityModels.kt](https://github.com/0x21sh/homie/blob/dc540538/app/src/main/java/com/m57/hermescontrol/ui/activity/ActivityModels.kt) builds ActivityFeed via loadActivityFeed. Count working sessions from session.active_list using Activity's profile scope. Count actual approval.pending requests. Waiting sessions can generate placeholder rows and partial profile failures can escape feed.failed. Track completeness per metric before aggregation. Show a dash for unknown totals.
- [MainActivity.kt](https://github.com/0x21sh/homie/blob/dc540538/app/src/main/java/com/m57/hermescontrol/MainActivity.kt) hosts AppLockHost. Pass only the open action through the gated entry flow. Use [NavigationController.kt](https://github.com/0x21sh/homie/blob/dc540538/app/src/main/java/com/m57/hermescontrol/NavigationController.kt) for deduplication.

Save only local totals, completeness and sample time on authorized foreground refresh. Clear on logout or scope change and reject late results. No new API needed. First use shows Open to sync. Known disconnect shows Offline, otherwise mark samples older than 30 minutes as stale at next render. Replace expired counts with dashes. Wide cards include the time of the last sample. Opening Activity triggers a fresh read when permitted.

[AppWidget updates](https://developer.android.com/develop/ui/views/appwidgets/advanced) have a 30-minute periodic minimum. Use that callback for local age checks only. [Periodic WorkManager](https://developer.android.com/develop/background-work/background-tasks/persistent/getting-started/define-work) has a 15-minute minimum. [Doze](https://developer.android.com/training/monitoring-device-state/doze-standby), battery policies and launcher caching can delay jobs, alarms and redraws. No exact alarm, background socket or live guarantee. A future push option would need a gateway signal and a separate privacy review.

### Acceptance checks

1. Install both widgets, resize through all sizes in light and dark with large text and TalkBack. Verify call launch still works.
2. Check complete zero, three approvals in one session, 100 working sessions and partial RPC failure. Compare against source data. Inspect all text and descriptions for private fields.
3. Force offline, delayed refresh, process death and reconnect. Verify timestamps, unknown states and recovery. Switch accounts during refresh and confirm no old counts return.
4. Test cold and warm taps, repeated taps, locked device and cancelled app unlock. Verify the Activity screen opens once only after admission.
