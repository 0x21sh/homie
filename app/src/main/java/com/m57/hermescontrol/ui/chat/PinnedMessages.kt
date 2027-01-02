package com.m57.hermescontrol.ui.chat

import com.m57.hermescontrol.data.session.PinnedMessage
import com.m57.hermescontrol.data.session.sameTarget

internal const val PIN_PREVIEW_MAX_CHARS = 280

/** Builds the stored pin record from a live or restored message. */
internal fun ChatMessage.toPinnedMessage(now: Long = System.currentTimeMillis()): PinnedMessage =
    PinnedMessage(
        messageId = id,
        restId = canonicalRestId,
        rowId = knownRowId,
        preview =
            content
                .trim()
                .replace(Regex("\\s+"), " ")
                .take(PIN_PREVIEW_MAX_CHARS),
        role = role.name,
        pinnedAt = now,
    )

/** True when [message] is the source of this pin, across live/canonical ids or gateway row id. */
internal fun PinnedMessage.matches(message: ChatMessage): Boolean =
    sameTarget(
        messageId = message.id,
        restId = message.canonicalRestId,
        rowId = message.knownRowId,
    )
