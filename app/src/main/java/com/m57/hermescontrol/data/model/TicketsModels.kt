package com.m57.hermescontrol.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Project shown by the Tickets app in v1. */
const val TICKETS_PROJECT = "homie"

/** Limit the plugin puts on one message to an agent, and on a note or issue body. */
const val TICKETS_MAX_MESSAGE_LENGTH = 20_000

/** Limit the plugin puts on one issue title. */
const val TICKETS_MAX_TITLE_LENGTH = 300

/** GitHub login of the owner in v1 („Meine“, foreign-author warning). The only place this name is pinned. */
const val TICKETS_OWNER = "0x21sh"

@Serializable
data class TicketsOverviewResponse(
    val version: Int = 1,
    val project: String = TICKETS_PROJECT,
    @SerialName("generatedAt") val generatedAt: String? = null,
    @SerialName("t3Available") val t3Available: Boolean = true,
    val repository: TicketsRepositoryInfo? = null,
    val slots: TicketsSlots? = null,
    val models: List<TicketsModelOption> = emptyList(),
    val tickets: List<TicketsTicket> = emptyList(),
)

@Serializable
data class TicketsTicketDetailResponse(
    val version: Int = 1,
    val project: String = TICKETS_PROJECT,
    @SerialName("generatedAt") val generatedAt: String? = null,
    @SerialName("t3Available") val t3Available: Boolean = true,
    val repository: TicketsRepositoryInfo? = null,
    val slots: TicketsSlots? = null,
    val ticket: TicketsTicketDetail? = null,
    val messages: List<TicketsMessage> = emptyList(),
)

@Serializable
data class TicketsRepositoryInfo(
    val repo: String = "",
    val permission: String? = null,
    @SerialName("defaultBranch") val defaultBranch: String? = null,
    val archived: Boolean = false,
    @SerialName("issuesEnabled") val issuesEnabled: Boolean = true,
    val visibility: String? = null,
) {
    /** GitHub permission that allows an agent to push. Unknown/empty is left to the helper. */
    val canWrite: Boolean
        get() {
            val value = permission?.trim()?.uppercase().orEmpty()
            return value.isEmpty() || value in WRITE_PERMISSIONS
        }

    private companion object {
        val WRITE_PERMISSIONS = setOf("WRITE", "MAINTAIN", "ADMIN")
    }
}

@Serializable
data class TicketsSlots(
    val max: Int? = null,
    val used: Int? = null,
    @SerialName("occupiedBy") val occupiedBy: List<TicketsSlotOccupant> = emptyList(),
)

@Serializable
data class TicketsSlotOccupant(
    val ticket: String = "",
    val status: String? = null,
)

@Serializable
data class TicketsModelOption(
    val id: String = "",
    val model: String = "",
    val default: Boolean = false,
)

@Serializable
data class TicketsTicket(
    val number: Int = 0,
    val title: String = "",
    val url: String = "",
    val author: String = "",
    @SerialName("authorTrusted") val authorTrusted: Boolean? = null,
    val assignees: List<String> = emptyList(),
    val labels: List<String> = emptyList(),
    @SerialName("updatedAt") val updatedAt: String = "",
    val phase: String = "unknown",
    val reason: String? = null,
    @SerialName("pullRequests") val pullRequests: List<TicketsPullRequest> = emptyList(),
    val thread: TicketsThread? = null,
)

@Serializable
data class TicketsTicketDetail(
    val number: Int = 0,
    val title: String = "",
    val url: String = "",
    val author: String = "",
    @SerialName("authorTrusted") val authorTrusted: Boolean? = null,
    val assignees: List<String> = emptyList(),
    val labels: List<String> = emptyList(),
    @SerialName("updatedAt") val updatedAt: String = "",
    val phase: String = "unknown",
    val reason: String? = null,
    @SerialName("pullRequests") val pullRequests: List<TicketsPullRequest> = emptyList(),
    val thread: TicketsThread? = null,
    val body: String = "",
)

@Serializable
data class TicketsPullRequest(
    val number: Int = 0,
    val url: String = "",
    val draft: Boolean = false,
    val ci: String? = null,
)

@Serializable
data class TicketsThread(
    val id: String = "",
    val status: String? = null,
    val model: String? = null,
    val link: String? = null,
    @SerialName("updatedAt") val updatedAt: String? = null,
)

@Serializable
data class TicketsMessage(
    val role: String = "",
    val text: String = "",
)

/** The editable draft returned by the model before anything is created. */
@Serializable
data class TicketsDraft(
    val title: String = "",
    val body: String = "",
    val labels: List<String> = emptyList(),
)

@Serializable
data class TicketsDraftResponse(
    val version: Int = 1,
    val promptVersion: String = "",
    val draft: TicketsDraft? = null,
)

/** Answer from the create route: the new issue number and GitHub URL. */
@Serializable
data class TicketsCreateResponse(
    val version: Int = 1,
    val project: String = TICKETS_PROJECT,
    val number: Int = 0,
    val url: String = "",
)

/** Answer to a writing route; only the assignee routes carry [assignees]. */
@Serializable
data class TicketsWriteResponse(
    val version: Int,
    val assignees: List<String>? = null,
)

@Serializable
data class TicketsErrorEnvelope(
    val version: Int = 0,
    val error: TicketsErrorBody? = null,
)

@Serializable
data class TicketsErrorBody(
    val code: String = "",
    val message: String = "",
)

/** Case-insensitive because GitHub logins are compared that way. */
fun isMyTicket(assignees: List<String>): Boolean = assignees.any { it.trim().equals(TICKETS_OWNER, ignoreCase = true) }
