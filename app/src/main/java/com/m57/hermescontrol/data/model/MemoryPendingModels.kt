package com.m57.hermescontrol.data.model

import kotlinx.serialization.Serializable

/** `GET /api/memory/pending`: memory writes the gateway holds back until someone reviews them. */
@Serializable
data class PendingMemoryResponse(
    val items: List<PendingMemoryItem> = emptyList(),
)

@Serializable
data class PendingMemoryItem(
    val id: String,
    val origin: String = "",
    /** "memory" (MEMORY.md) or "user" (USER.md). */
    val target: String = "memory",
    val action: String = "",
    val createdAt: Double = 0.0,
    val summary: String = "",
    /** The entry this write was made against has changed since; approving is refused. */
    val stale: Boolean = false,
    /** The server cannot verify what this write would change; approving is refused. */
    val unpinned: Boolean = false,
    val operations: List<PendingMemoryOperation> = emptyList(),
)

/** One change of a pending write: the whole entry before and after. */
@Serializable
data class PendingMemoryOperation(
    val action: String = "",
    val before: String? = null,
    val after: String? = null,
)

/** Body of approve/discard. [ids] narrows `all` to the records the reviewer was shown. */
@Serializable
data class PendingMemoryReviewBody(
    val ids: List<String>? = null,
)

@Serializable
data class PendingMemoryReviewResult(
    val applied: Int = 0,
    val discarded: Int = 0,
    val failed: List<PendingMemoryFailure> = emptyList(),
    val warnings: List<String> = emptyList(),
)

@Serializable
data class PendingMemoryFailure(
    val id: String = "",
    val error: String = "",
)
