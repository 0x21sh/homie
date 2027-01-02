package com.m57.hermescontrol.ui.bots

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.BotNotificationMute
import com.m57.hermescontrol.ui.common.ActionSheet
import com.m57.hermescontrol.ui.common.SheetHeader
import com.m57.hermescontrol.ui.common.SheetRow
import com.m57.hermescontrol.ui.common.TonalDivider
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.max

/** Short localized clock/date for a mute deadline, e.g. "14:30" or "03.01., 14:30". */
internal fun formatBotMuteDeadline(
    untilMs: Long,
    nowMs: Long,
    zone: ZoneId = ZoneId.systemDefault(),
    locale: Locale = Locale.getDefault(),
): String {
    val until = Instant.ofEpochMilli(untilMs).atZone(zone)
    val now = Instant.ofEpochMilli(nowMs).atZone(zone)
    val time = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale).format(until)
    if (until.toLocalDate() == now.toLocalDate()) return time
    val date = DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(locale).format(until)
    return "$date $time"
}

/** Remaining mute duration, rounded up to whole minutes so "still < 1 min" is truthful. */
@Composable
internal fun botMuteRemainingLabel(
    untilMs: Long,
    nowMs: Long,
): String {
    val remainingMs = max(0L, untilMs - nowMs)
    val totalMinutes = (remainingMs + 59_999L) / 60_000L
    if (totalMinutes <= 0L) return stringResource(R.string.bot_notifications_mute_remaining_less_minute)
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return if (hours > 0L) {
        stringResource(R.string.bot_notifications_mute_remaining_hours, hours, minutes)
    } else {
        stringResource(R.string.bot_notifications_mute_remaining_minutes, totalMinutes)
    }
}

/** Picker for a single bot's temporary notification mute (1 hour, until tomorrow, unmute, cancel). */
@Composable
internal fun BotNotificationMuteSheet(
    nowMs: Long,
    muteUntil: Long?,
    onMuteOneHour: (Long) -> Unit,
    onMuteUntilTomorrow: (Long) -> Unit,
    onUnmute: () -> Unit,
    onDismiss: () -> Unit,
    zone: ZoneId = ZoneId.systemDefault(),
) {
    val activeUntil = muteUntil?.takeIf { BotNotificationMute.isActive(it, nowMs) }
    val oneHourUntil = BotNotificationMute.oneHourFrom(nowMs)
    val tomorrowUntil = BotNotificationMute.untilTomorrow(nowMs, zone)
    ActionSheet(onDismiss = onDismiss) {
        SheetHeader(
            title = stringResource(R.string.bot_notifications_mute_sheet_title),
            onClose = onDismiss,
        )
        SheetRow(
            label = stringResource(R.string.bot_notifications_mute_sheet_desc),
            onClick = {},
            enabled = false,
        )
        if (activeUntil != null) {
            SheetRow(
                label =
                    stringResource(
                        R.string.bot_notifications_mute_sheet_active,
                        formatBotMuteDeadline(activeUntil, nowMs, zone),
                    ),
                onClick = {},
                enabled = false,
            )
        }
        SheetRow(
            label = stringResource(R.string.bot_notifications_mute_one_hour),
            supporting =
                stringResource(
                    R.string.bot_notifications_mute_one_hour_desc,
                    formatBotMuteDeadline(oneHourUntil, nowMs, zone),
                ),
            icon = Icons.Outlined.Timer,
            onClick = { onMuteOneHour(oneHourUntil) },
            modifier = Modifier.testTag("bot_mute_one_hour"),
        )
        SheetRow(
            label = stringResource(R.string.bot_notifications_mute_until_tomorrow),
            supporting =
                stringResource(
                    R.string.bot_notifications_mute_until_tomorrow_desc,
                    formatBotMuteDeadline(tomorrowUntil, nowMs, zone),
                ),
            icon = Icons.Outlined.Schedule,
            onClick = { onMuteUntilTomorrow(tomorrowUntil) },
            modifier = Modifier.testTag("bot_mute_until_tomorrow"),
        )
        TonalDivider()
        if (activeUntil != null) {
            SheetRow(
                label = stringResource(R.string.bot_notifications_mute_unmute),
                icon = Icons.Outlined.NotificationsActive,
                onClick = onUnmute,
                modifier = Modifier.testTag("bot_mute_unmute_sheet"),
            )
        }
        SheetRow(
            label = stringResource(R.string.bot_notifications_mute_cancel),
            icon = Icons.Filled.Close,
            onClick = onDismiss,
            modifier = Modifier.testTag("bot_mute_cancel"),
        )
    }
}
