package com.m57.hermescontrol.ui.inbox

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.ws.ClarifyActivityNotices
import com.m57.hermescontrol.data.ws.HermesWsClient
import com.m57.hermescontrol.data.ws.InboxAttentionItem
import kotlinx.coroutines.delay

@Composable
internal fun rememberInboxClarifyActivity(
    item: InboxAttentionItem,
    owner: DataScope?,
): Boolean {
    val notice by ClarifyActivityNotices.state.collectAsStateWithLifecycle()
    val generation = HermesWsClient.connectionGeneration
    val remaining =
        notice?.remainingMs(owner, generation, item.runtimeSessionId, item.approvalId, SystemClock.elapsedRealtime())
            ?: 0L
    var visible by remember(notice, owner, generation, item.runtimeSessionId, item.approvalId) {
        mutableStateOf(remaining > 0L)
    }
    LaunchedEffect(notice, owner, generation, item.runtimeSessionId, item.approvalId) {
        if (remaining > 0L) delay(remaining)
        visible = false
    }
    return visible
}
