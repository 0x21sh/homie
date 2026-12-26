package com.m57.hermescontrol.notification

/** Ledger identities of one completed turn. Without a [sourceKey] the notice is posted without a duplicate check. */
internal data class CompletionDeliveryKeys(
    val sourceKey: String?,
    val aliasKeys: List<String> = emptyList(),
)

/**
 * Picks the ledger identities for a completed turn, shared with the push path through
 * [replyMessageRowSourceKey].
 *
 * The newest assistant row only stands in for the turn's own row when it can belong to that turn:
 * - A failed turn may not have stored a reply, so the newest row can be the previous, already
 *   announced one. Using it would swallow the failure notice.
 * - A row at or below [beforeMessageId] existed before the turn started.
 *
 * @param correlatedRowId row proven to belong to this turn, if any.
 * @param beforeMessageId the turn's lower bound, read before correlation consumes it; null if unknown.
 */
internal suspend fun completionDeliveryKeys(
    sessionId: String?,
    failed: Boolean,
    admissionId: String? = null,
    correlatedRowId: Int? = null,
    beforeMessageId: Int? = null,
    latestAssistantRow: suspend (String) -> Int?,
): CompletionDeliveryKeys {
    if (sessionId.isNullOrBlank()) return CompletionDeliveryKeys(sourceKey = null)
    val rowId =
        when {
            failed -> null
            correlatedRowId != null -> correlatedRowId
            else -> latestAssistantRow(sessionId)?.takeIf { beforeMessageId == null || it > beforeMessageId }
        }
    val rowKey = rowId?.let { replyMessageRowSourceKey(sessionId, it) }
    if (admissionId.isNullOrBlank()) return CompletionDeliveryKeys(sourceKey = rowKey)
    return CompletionDeliveryKeys(
        sourceKey = replyCompletionSourceKey(sessionId, admissionId),
        aliasKeys = listOfNotNull(rowKey),
    )
}
