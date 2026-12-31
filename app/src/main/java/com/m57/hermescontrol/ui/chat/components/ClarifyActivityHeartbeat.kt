package com.m57.hermescontrol.ui.chat.components

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.m57.hermescontrol.ui.chat.ClarifyUi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay

private const val REPORT_INTERVAL_MS = 5_000L

/** Best-effort timeout renewal. The answer path must never depend on this optional RPC. */
internal class ClarifyActivityHeartbeat(
    private val now: () -> Long,
    private val report: suspend () -> Boolean,
) {
    private var lastAttempt: Long? = null

    suspend fun edited(): Boolean {
        val started = now()
        if (lastAttempt?.let { started - it < REPORT_INTERVAL_MS } == true) return false
        lastAttempt = started
        return try {
            report()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Older authorities may reject the method. Keep the card editable and its timeout unchanged.
            false
        }
    }
}

internal class ClarifyCardActivity(
    val confirmed: Boolean,
    val edited: () -> Unit,
)

@Composable
internal fun rememberClarifyActivity(
    request: ClarifyUi,
    report: (suspend (ClarifyUi) -> Boolean)?,
): ClarifyCardActivity {
    val edits = remember(request.sessionId, request.requestIds) { Channel<Unit>(Channel.CONFLATED) }
    val currentRequest by rememberUpdatedState(request)
    val currentReport by rememberUpdatedState(report)
    var confirmation by remember(edits) { mutableIntStateOf(0) }
    var confirmed by remember(edits) { mutableStateOf(false) }
    LaunchedEffect(edits) {
        val heartbeat =
            ClarifyActivityHeartbeat(SystemClock::elapsedRealtime) {
                currentReport?.invoke(currentRequest) == true
            }
        for (edit in edits) {
            if (heartbeat.edited()) {
                confirmed = true
                confirmation++
            }
        }
    }
    LaunchedEffect(edits, confirmation) {
        if (confirmation > 0) {
            delay(REPORT_INTERVAL_MS)
            confirmed = false
        }
    }
    return ClarifyCardActivity(confirmed) { if (report != null) edits.trySend(Unit) }
}
