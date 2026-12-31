package com.m57.hermescontrol.data.ws

/**
 * Approval request kind (`ApprovalRequestParams.kind`). Absent means [COMMAND]:
 * older gateways never send it. `access` and `network` come from a sandbox
 * plugin asking about a folder or a website; `spend` asks permission for a
 * paid action (server preview `main` 4a08fca7cf).
 */
enum class ApprovalKind(
    val wire: String,
) {
    COMMAND("command"),
    ACCESS("access"),
    NETWORK("network"),
    SCHEDULE("schedule"),
    SCHEDULE_EDIT("schedule_edit"),
    SPEND("spend"),
    ;

    /** Folder and site cards outlive their turn: the sandbox still waits for the answer. */
    val isSandbox: Boolean get() = this == ACCESS || this == NETWORK
}

/** One job of a batched `schedule` approval card (`ApprovalJob`). `index` is 1-based. */
data class ApprovalJob(
    val index: Int,
    val name: String = "",
    val summary: String = "",
)

/** The change of a file write awaiting approval (`ApprovalFileDiff`). */
data class ApprovalFileDiff(
    val path: String,
    /** Unified diff, secrets already masked by the gateway. */
    val diff: String,
    /** Too long to send whole: its middle is left out. */
    val partial: Boolean = false,
)

/** Kind-specific fields of an approval request, already validated. */
internal data class ApprovalKindFields(
    val kind: ApprovalKind,
    val path: String?,
    /** `read` or `read_write`. */
    val access: String?,
    val host: String?,
    val label: String?,
    val risk: String?,
    val jobs: List<ApprovalJob>? = null,
    val fileDiff: ApprovalFileDiff? = null,
    /** A card for a job Hermes suggested: the user may ignore it, new input dismisses it. */
    val optional: Boolean = false,
)

/** Parse `file_diff`; a card without a path or a diff keeps only its description. */
internal fun parseApprovalFileDiff(raw: Any?): ApprovalFileDiff? {
    val map = raw as? Map<*, *> ?: return null
    val path = (map["path"] as? String)?.takeIf { it.isNotBlank() } ?: return null
    val diff = (map["diff"] as? String)?.takeIf { it.isNotBlank() } ?: return null
    return ApprovalFileDiff(path = path, diff = diff, partial = map["partial"] == true)
}

/** Parse `jobs` from a batched `schedule` approval payload; ignores entries without an int `index`. */
internal fun parseApprovalJobs(raw: Any?): List<ApprovalJob>? {
    val items = raw as? List<*> ?: return null
    val jobs =
        items.mapNotNull { entry ->
            val map = entry as? Map<*, *> ?: return@mapNotNull null
            val rawIndex = map["index"] ?: return@mapNotNull null
            val index =
                when (rawIndex) {
                    is Int -> rawIndex
                    is Long -> rawIndex.toInt().takeIf { it.toLong() == rawIndex }
                    is Double -> rawIndex.toInt().takeIf { rawIndex.isFinite() && rawIndex % 1.0 == 0.0 }
                    is Float -> rawIndex.toInt().takeIf { rawIndex.isFinite() && rawIndex % 1.0f == 0.0f }
                    else -> null
                } ?: return@mapNotNull null
            ApprovalJob(
                index = index,
                name = (map["name"] as? String).orEmpty(),
                summary = (map["summary"] as? String).orEmpty(),
            )
        }
    return jobs.takeIf { it.isNotEmpty() }
}

/**
 * Read the kind fields of an approval payload (live event, server request, or
 * `approval.pending` entry). Returns null when the request must be refused: an
 * unknown kind, a folder request without a path, or a site request without a
 * host (desktop `eafc0baff0`). Callers then show no card and send no ack.
 */
internal fun parseApprovalKindFields(map: Map<*, *>): ApprovalKindFields? {
    fun text(key: String): String? = (map[key] as? String)?.takeIf { it.isNotBlank() }
    val path = text("path")
    val host = text("host")

    // Canonical session authority (`PendingControls.register`) tags approval prompts with
    // `kind = "approval"` (vs `"clarify"`, #2012) and names the card in `approval_kind`. It sends no
    // folder or site, and the prompt must stay answerable: such a card falls back to a plain one.
    val rawKind = map["kind"]
    val kind =
        when (rawKind) {
            null -> {
                ApprovalKind.COMMAND
            }

            "approval" -> {
                ApprovalKind.entries
                    .firstOrNull { it.wire == map["approval_kind"] }
                    ?.takeUnless { it == ApprovalKind.ACCESS && path == null }
                    ?.takeUnless { it == ApprovalKind.NETWORK && host == null }
                    ?: ApprovalKind.COMMAND
            }

            is String -> {
                ApprovalKind.entries.firstOrNull { it.wire == rawKind } ?: return null
            }

            else -> {
                return null
            }
        }
    if (kind == ApprovalKind.ACCESS && path == null) return null
    if (kind == ApprovalKind.NETWORK && host == null) return null
    return ApprovalKindFields(
        kind = kind,
        path = path,
        access = text("access"),
        host = host,
        label = text("label"),
        risk = text("risk"),
        jobs = parseApprovalJobs(map["jobs"]),
        fileDiff = parseApprovalFileDiff(map["file_diff"]),
        optional = map["optional"] == true,
    )
}

/** JSON-RPC answer for a malformed folder/site approval request: code and message. */
internal const val MALFORMED_APPROVAL_CODE = -32602
internal const val MALFORMED_APPROVAL_MESSAGE = "approval request is missing the folder or site it asks about"

/** True for an "approval" server request that must be refused (see [parseApprovalKindFields]). */
internal fun isMalformedApprovalRequest(request: WsEvent.ServerRequest): Boolean =
    request.method == "approval" && parseApprovalKindFields(request.params) == null
