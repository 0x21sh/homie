package com.m57.hermescontrol.ui.tickets

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.m57.hermescontrol.data.model.TicketsOverviewResponse
import com.m57.hermescontrol.data.model.TicketsProjectsResponse
import com.m57.hermescontrol.data.model.TicketsRepositoryInfo
import com.m57.hermescontrol.data.model.TicketsSlots
import com.m57.hermescontrol.data.model.TicketsThread
import com.m57.hermescontrol.data.model.TicketsTicket
import com.m57.hermescontrol.data.model.TicketsTicketDetail
import com.m57.hermescontrol.data.model.isMyTicket
import com.m57.hermescontrol.data.remote.NetworkError
import com.m57.hermescontrol.data.repository.parseTicketsErrorBody
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.text.DateFormat
import java.time.Instant
import java.util.Date
import java.util.Locale

internal const val TICKETS_POLL_INTERVAL_MS = 30_000L

enum class TicketsFilter {
    ALL,
    MINE,
}

enum class TicketsPhase(
    val wire: String,
) {
    NEEDS_YOU("needs_you"),
    WORKING("working"),
    PR_OPEN("pr_open"),
    OPEN("open"),
    DONE("done"),
    UNKNOWN("unknown"),
    ;

    companion object {
        fun fromWire(raw: String?): TicketsPhase =
            entries.firstOrNull { it.wire == raw?.trim()?.lowercase() } ?: UNKNOWN
    }
}

enum class TicketsReason(
    val wire: String?,
) {
    NONE(null),
    QUESTION("question"),
    CI_FAILED("ci_failed"),
    NO_OPEN_PR("no_open_pr"),
    CI_RUNNING("ci_running"),
    READY("ready"),
    UNKNOWN(""),
    ;

    companion object {
        fun fromWire(raw: String?): TicketsReason {
            if (raw == null) return NONE
            val normalized = raw.trim().lowercase()
            return entries.firstOrNull { it != NONE && it != UNKNOWN && it.wire == normalized } ?: UNKNOWN
        }
    }
}

enum class TicketsCiStatus(
    val wire: String,
) {
    FAILED("failed"),
    RUNNING("running"),
    PASSED("passed"),
    NONE("none"),
    UNKNOWN(""),
    ;

    companion object {
        fun fromWire(raw: String?): TicketsCiStatus =
            entries.firstOrNull { it != UNKNOWN && it.wire == raw?.trim()?.lowercase() } ?: UNKNOWN
    }
}

data class TicketsGroup(
    val phase: TicketsPhase,
    val tickets: List<TicketsTicket>,
    val totalCount: Int = tickets.size,
)

/** Groups tickets by the phase the helper computed; `done` stays capped at the ten newest. */
fun groupTickets(
    tickets: List<TicketsTicket>,
    filter: TicketsFilter,
    viewer: String?,
): List<TicketsGroup> {
    val filtered = tickets.filter { filter == TicketsFilter.ALL || isMyTicket(it.assignees, viewer) }
    return TicketsPhase.entries.mapNotNull { phase ->
        val all =
            filtered
                .filter { TicketsPhase.fromWire(it.phase) == phase }
                .sortedByDescending { it.updatedAt }
        if (all.isEmpty()) {
            null
        } else {
            TicketsGroup(
                phase = phase,
                tickets = if (phase == TicketsPhase.DONE) all.take(10) else all,
                totalCount = all.size,
            )
        }
    }
}

sealed interface TicketsSlotsState {
    data object Unknown : TicketsSlotsState

    data class Known(
        val used: Int,
        val max: Int,
    ) : TicketsSlotsState
}

fun ticketsSlotsState(
    t3Available: Boolean,
    slots: TicketsSlots?,
): TicketsSlotsState {
    if (!t3Available) return TicketsSlotsState.Unknown
    val used = slots?.used ?: return TicketsSlotsState.Unknown
    val max = slots.max ?: return TicketsSlotsState.Unknown
    return TicketsSlotsState.Known(used, max)
}

fun ticketsSlotsState(overview: TicketsOverviewResponse): TicketsSlotsState =
    ticketsSlotsState(overview.t3Available, overview.slots)

/** Index into the four-step progress (open, work, PR, done) or null when no step is known. */
fun ticketProgressStep(
    phase: TicketsPhase,
    reason: TicketsReason,
): Int? =
    when (phase) {
        TicketsPhase.OPEN -> {
            0
        }

        TicketsPhase.WORKING -> {
            1
        }

        TicketsPhase.PR_OPEN -> {
            2
        }

        TicketsPhase.DONE -> {
            3
        }

        TicketsPhase.NEEDS_YOU -> {
            when (reason) {
                TicketsReason.CI_FAILED, TicketsReason.CI_RUNNING, TicketsReason.READY -> 2
                else -> 1
            }
        }

        TicketsPhase.UNKNOWN -> {
            null
        }
    }

/** Why „An Agenten geben“ is locked. The helper still decides; this only mirrors what it last said. */
enum class TicketsStartBlock {
    T3_OFF,
    HAS_THREAD,
    CLOSED,
    NOT_ALLOWED,
    SLOTS_UNKNOWN,
    SLOTS_FULL,
    NO_WRITE_PERMISSION,
}

fun ticketsStartBlock(
    phase: String,
    hasThread: Boolean,
    t3Available: Boolean,
    slots: TicketsSlots?,
    permission: String? = null,
    projectCanStart: Boolean = true,
): TicketsStartBlock? =
    when {
        TicketsPhase.fromWire(phase) == TicketsPhase.DONE -> {
            TicketsStartBlock.CLOSED
        }

        hasThread -> {
            TicketsStartBlock.HAS_THREAD
        }

        !projectCanStart -> {
            TicketsStartBlock.NOT_ALLOWED
        }

        !TicketsRepositoryInfo(permission = permission).canWrite -> {
            TicketsStartBlock.NO_WRITE_PERMISSION
        }

        !t3Available -> {
            TicketsStartBlock.T3_OFF
        }

        else -> {
            when (val state = ticketsSlotsState(true, slots)) {
                TicketsSlotsState.Unknown -> TicketsStartBlock.SLOTS_UNKNOWN
                is TicketsSlotsState.Known -> TicketsStartBlock.SLOTS_FULL.takeIf { state.used >= state.max }
            }
        }
    }

/**
 * The pull request a ready ticket can merge from the top bar, or null when there is nothing to merge.
 *
 * Exactly one open pull request, not a draft, no failed/running/unknown CI, and the ticket is not done.
 * A green pull request without any checks reports `ci = "none"`, which counts as ready just like the
 * helper accepts it.
 */
fun ticketsMergeTarget(ticket: TicketsTicketDetail): Int? {
    if (TicketsPhase.fromWire(ticket.phase) == TicketsPhase.DONE) return null
    val pr = ticket.pullRequests.singleOrNull() ?: return null
    if (pr.draft) return null
    val ci = TicketsCiStatus.fromWire(pr.ci)
    if (ci != TicketsCiStatus.PASSED && ci != TicketsCiStatus.NONE) return null
    return pr.number.takeIf { it > 0 }
}

/** True while an agent thread can still be working on or messaging about the ticket. */
fun ticketsThreadActive(thread: TicketsThread?): Boolean {
    if (thread == null || thread.id.isBlank()) return false
    val status =
        thread.status
            ?.trim()
            ?.lowercase()
            .orEmpty()
    return status !in setOf("done", "completed", "finished", "cancelled", "canceled", "failed", "stopped")
}

/** Trust comes from GitHub's authorAssociation via the server; missing data is treated as foreign. */
fun isForeignAuthor(ticket: TicketsTicketDetail): Boolean = ticket.authorTrusted != true

internal const val TICKETS_EXCERPT_LENGTH = 600

fun ticketBodyExcerpt(body: String): String {
    val text = body.trim()
    return if (text.length <= TICKETS_EXCERPT_LENGTH) text else text.take(TICKETS_EXCERPT_LENGTH).trimEnd() + "…"
}

enum class TicketsAction {
    ASSIGN,
    START,
    SEND,
    MERGE,
    EDIT,
}

/** Comma-separated labels as typed in the create and edit forms. */
fun parseTicketLabels(labelsInput: String): List<String> =
    labelsInput
        .split(',')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()

/**
 * A failed write. With [outcomeUnknown] the command may still have run, or still be running, so the
 * app reloads the ticket and never sends it again by itself.
 */
data class TicketsWriteProblem(
    val action: TicketsAction,
    val outcomeUnknown: Boolean,
    val code: String?,
    val message: String?,
)

/** A failed create. Only [outcomeUnknown] is false when the helper refused before calling GitHub. */
data class TicketsCreateProblem(
    val outcomeUnknown: Boolean,
    val code: String? = null,
    val message: String? = null,
)

/**
 * Refusals the helper or plugin give before anything happens. `github_unavailable` is one only for a
 * start, which fails before the thread is created; an assignment may have reached GitHub already.
 */
private val REFUSED_WRITE_CODES =
    setOf(
        "bad_request",
        "not_found",
        "already_started",
        "not_started",
        "slots_full",
        "issue_changed",
        "foreign_author",
        "not_mergeable",
        "no_write_permission",
        "github_unavailable",
    )

const val TICKETS_CODE_NOT_SUPPORTED = "not_supported"

fun classifyTicketsWrite(
    action: TicketsAction,
    error: NetworkError,
): TicketsWriteProblem {
    fun problem(
        unknown: Boolean,
        code: String? = null,
        message: String? = null,
    ) = TicketsWriteProblem(action, unknown, code, message?.takeIf { it.isNotBlank() })

    return when (error) {
        is NetworkError.Http -> {
            val envelope = parseTicketsErrorBody(error.rawBody)
            when {
                envelope != null -> {
                    val lostAnswer =
                        envelope.code == "github_unavailable" &&
                            (action == TicketsAction.ASSIGN || action == TicketsAction.EDIT)
                    val refusedProject =
                        action == TicketsAction.EDIT &&
                            envelope.code in setOf("not_allowed", "not_approved", "forbidden", "project_not_allowed")
                    val unknown = lostAnswer || (envelope.code !in REFUSED_WRITE_CODES && !refusedProject)
                    problem(unknown, envelope.code, envelope.message)
                }

                // No plugin, or one from before it could write.
                error.code == 404 || error.code == 405 -> {
                    problem(false, TICKETS_CODE_NOT_SUPPORTED)
                }

                else -> {
                    problem(error.code !in 400..499, message = error.message)
                }
            }
        }

        is NetworkError.AuthExpired -> {
            problem(false, message = error.message)
        }

        is NetworkError.Connection -> {
            problem(true, message = error.message)
        }

        is NetworkError.Unknown -> {
            problem(true, message = error.message)
        }
    }
}

private val REFUSED_CREATE_CODES =
    setOf("bad_request", "not_allowed", "not_approved", "forbidden", "project_not_allowed", "no_write_permission")

/** Same envelope rules as [classifyTicketsWrite], narrowed to the create route. */
fun classifyTicketsCreate(error: NetworkError): TicketsCreateProblem {
    fun problem(
        unknown: Boolean,
        code: String? = null,
        message: String? = null,
    ) = TicketsCreateProblem(unknown, code, message?.takeIf { it.isNotBlank() })

    return when (error) {
        is NetworkError.Http -> {
            val envelope = parseTicketsErrorBody(error.rawBody)
            when {
                envelope != null -> {
                    problem(envelope.code !in REFUSED_CREATE_CODES, envelope.code, envelope.message)
                }

                error.code == 404 || error.code == 405 -> {
                    problem(false, TICKETS_CODE_NOT_SUPPORTED)
                }

                else -> {
                    problem(error.code !in 400..499, message = error.message)
                }
            }
        }

        is NetworkError.AuthExpired -> {
            problem(false, message = error.message)
        }

        is NetworkError.Connection -> {
            problem(true, message = error.message)
        }

        is NetworkError.Unknown -> {
            problem(true, message = error.message)
        }
    }
}

sealed interface TicketsFailure {
    data object PluginMissing : TicketsFailure

    data object DevUnreachable : TicketsFailure

    data class Server(
        val code: String,
        val message: String?,
    ) : TicketsFailure

    data class General(
        val message: String?,
    ) : TicketsFailure
}

private val KNOWN_TICKET_ERROR_CODES =
    setOf(
        "bad_request",
        "not_found",
        "github_unavailable",
        "dev_unreachable",
        "timeout",
        "helper_failed",
        "issue_changed",
        "foreign_author",
        "not_mergeable",
        "no_write_permission",
        "draft_failed",
        "model_unavailable",
    )

fun classifyTicketsError(error: NetworkError): TicketsFailure =
    when (error) {
        is NetworkError.Http -> {
            val envelope = parseTicketsErrorBody(error.rawBody)
            if (envelope == null) {
                if (error.code == 404) {
                    TicketsFailure.PluginMissing
                } else {
                    TicketsFailure.General(error.message)
                }
            } else if (envelope.code !in KNOWN_TICKET_ERROR_CODES) {
                TicketsFailure.General(null)
            } else if (envelope.code == "dev_unreachable") {
                TicketsFailure.DevUnreachable
            } else {
                TicketsFailure.Server(envelope.code, envelope.message.takeIf { it.isNotBlank() })
            }
        }

        is NetworkError.Connection -> {
            TicketsFailure.General(error.message)
        }

        is NetworkError.AuthExpired -> {
            TicketsFailure.General(error.message)
        }

        is NetworkError.Unknown -> {
            TicketsFailure.General(error.message)
        }
    }

/** Old v1 plugins answer GET /projects with a plain 404; the view then falls back to `homie`. */
fun isProjectsRouteUnsupported(error: NetworkError): Boolean =
    error is NetworkError.Http &&
        error.code == 404 &&
        parseTicketsErrorBody(error.rawBody) == null

fun parseTicketInstantMillis(value: String?): Long? =
    value
        ?.takeIf { it.isNotBlank() }
        ?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }

fun formatTicketTime(
    epochMillis: Long,
    locale: Locale = Locale.getDefault(),
): String = DateFormat.getTimeInstance(DateFormat.SHORT, locale).format(Date(epochMillis))

/** Polls only while the screen lifecycle is at least STARTED, so backgrounded screens stay quiet. */
internal suspend fun runTicketsPolling(
    lifecycle: Lifecycle,
    intervalMs: Long = TICKETS_POLL_INTERVAL_MS,
    onRefresh: suspend () -> Unit,
) {
    lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
        while (currentCoroutineContext().isActive) {
            onRefresh()
            delay(intervalMs)
        }
    }
}

/** Plugin version this app expects; older running plugins show "update plugin" in the checklist. */
const val TICKETS_REQUIRED_PLUGIN_VERSION = "1.4.0"

enum class TicketsSetupIssue {
    OLD_PLUGIN,
    MISSING_PLUGIN,
    PLUGIN_OUTDATED,
    RESTART_NEEDED,
    HELPER_OUTDATED,
}

data class TicketsSetupState(
    val issues: Set<TicketsSetupIssue> = emptySet(),
    val runningVersion: String? = null,
    val installedVersion: String? = null,
    val helperVersion: String? = null,
    val requiredHelperVersion: String? = null,
) {
    val needsAttention: Boolean get() = issues.isNotEmpty()
}

/**
 * Compares dot-separated versions numerically. Missing leading `v` is accepted; a pre-release or
 * unparsable version returns null and is not treated as older.
 */
fun compareTicketVersions(
    actual: String?,
    required: String?,
): Int? {
    fun parts(value: String?): List<Int>? {
        val text = value?.trim()?.removePrefix("v").orEmpty()
        if (text.isEmpty()) return null
        val segments = text.split(".")
        if (segments.any { it.isEmpty() || !it.all(Char::isDigit) }) return null
        return segments.map { it.toInt() }
    }
    val a = parts(actual) ?: return null
    val b = parts(required) ?: return null
    for (index in 0 until maxOf(a.size, b.size)) {
        val left = a.getOrElse(index) { 0 }
        val right = b.getOrElse(index) { 0 }
        if (left != right) return left.compareTo(right)
    }
    return 0
}

/** Detects missing restarts and outdated plugins/helpers from the projects response. */
fun evaluateTicketsSetup(
    projects: TicketsProjectsResponse? = null,
    legacyPlugin: Boolean = false,
    pluginMissing: Boolean = false,
): TicketsSetupState {
    val issues = linkedSetOf<TicketsSetupIssue>()
    if (pluginMissing) {
        issues += TicketsSetupIssue.MISSING_PLUGIN
        return TicketsSetupState(issues = issues)
    }
    if (legacyPlugin) {
        issues += TicketsSetupIssue.OLD_PLUGIN
        return TicketsSetupState(issues = issues)
    }
    val response = projects ?: return TicketsSetupState()
    val running = response.runningVersion?.takeIf { it.isNotBlank() }
    val installed = response.installedVersion?.takeIf { it.isNotBlank() }
    val helper = response.helperVersion?.takeIf { it.isNotBlank() }
    val requiredHelper = response.requiredHelperVersion?.takeIf { it.isNotBlank() } ?: "0.4.0"
    if (installed != null) {
        if (compareTicketVersions(installed, TICKETS_REQUIRED_PLUGIN_VERSION)?.let { it < 0 } == true) {
            issues += TicketsSetupIssue.PLUGIN_OUTDATED
        }
        if (running != null && running != installed) {
            issues += TicketsSetupIssue.RESTART_NEEDED
        } else if (running == null) {
            issues += TicketsSetupIssue.PLUGIN_OUTDATED
        }
    } else if (running == null ||
        compareTicketVersions(running, TICKETS_REQUIRED_PLUGIN_VERSION)?.let { it < 0 } == true
    ) {
        issues += TicketsSetupIssue.PLUGIN_OUTDATED
    }
    if (helper == null || compareTicketVersions(helper, requiredHelper)?.let { it < 0 } == true) {
        issues += TicketsSetupIssue.HELPER_OUTDATED
    }
    return TicketsSetupState(
        issues = issues,
        runningVersion = running,
        installedVersion = installed,
        helperVersion = helper,
        requiredHelperVersion = requiredHelper,
    )
}

/** The one issue the compact banner should name first. */
fun primaryTicketsSetupIssue(state: TicketsSetupState): TicketsSetupIssue? =
    listOf(
        TicketsSetupIssue.MISSING_PLUGIN,
        TicketsSetupIssue.OLD_PLUGIN,
        TicketsSetupIssue.PLUGIN_OUTDATED,
        TicketsSetupIssue.RESTART_NEEDED,
        TicketsSetupIssue.HELPER_OUTDATED,
    ).firstOrNull { it in state.issues }
