package com.m57.hermescontrol.data.ws

import com.m57.hermescontrol.data.local.DataScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The latest locally confirmed renewal. The gateway does not broadcast other viewers' edits. */
internal data class ClarifyActivityNotice(
    val owner: DataScope,
    val generation: Int,
    val runtimeSessionId: String,
    val reportedAt: Long,
) {
    fun remainingMs(
        owner: DataScope?,
        generation: Int,
        runtimeSessionId: String?,
        approvalId: String?,
        now: Long,
    ): Long =
        if (this.owner == owner && this.generation == generation &&
            this.runtimeSessionId == runtimeSessionId && approvalId == null
        ) {
            (reportedAt + NOTICE_DURATION_MS - now).coerceIn(0L, NOTICE_DURATION_MS)
        } else {
            0L
        }

    private companion object {
        const val NOTICE_DURATION_MS = 15_000L
    }
}

internal object ClarifyActivityNotices {
    private val latest = MutableStateFlow<ClarifyActivityNotice?>(null)
    val state = latest.asStateFlow()

    fun record(notice: ClarifyActivityNotice) {
        latest.value = notice
    }
}
