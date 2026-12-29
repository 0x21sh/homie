package com.m57.hermescontrol.ui.chat

import com.m57.hermescontrol.data.model.SessionInfo
import com.m57.hermescontrol.data.model.forkParentId

/** One side chat in the tab strip: a branch session next to the main chat. */
data class SideChatTab(
    val id: String,
    val title: String,
)

/**
 * State of the side-chat strip in the bot chat: the main chat ([rootSessionId]) plus up to
 * [MAX_SIDE_CHATS] branch sessions of the same family.
 */
data class SideChatsUi(
    val rootSessionId: String? = null,
    val sideChats: List<SideChatTab> = emptyList(),
    val isCreating: Boolean = false,
) {
    val isFull: Boolean get() = sideChats.size >= MAX_SIDE_CHATS

    companion object {
        const val MAX_SIDE_CHATS = 3
    }
}

/**
 * Derives the strip from the gateway's session list (GET /api/sessions). A side chat is a
 * branch child of the main chat, identified the same way History nests sessions
 * ([forkParentId]: `_branched_from` first, legacy `parent_session_id` second; reset rows are
 * siblings, not forks). The rest of the app's sessions stay out of the strip.
 */
object SideChatTree {
    fun build(
        sessions: List<SessionInfo>,
        currentSessionId: String?,
        fallbackTitle: String,
    ): SideChatsUi {
        if (currentSessionId.isNullOrBlank()) return SideChatsUi()
        val byId = HashMap<String, SessionInfo>(sessions.size * 2)
        val byLineageRoot = HashMap<String, SessionInfo>()
        for (session in sessions) {
            if (session.id.isBlank()) continue
            byId[session.id] = session
            session.lineageRootId
                ?.trim()
                ?.takeIf(String::isNotEmpty)
                ?.let { byLineageRoot.putIfAbsent(it, session) }
        }

        fun rowOf(id: String): SessionInfo? = byId[id] ?: byLineageRoot[id]

        // A compression-projected tip stands in for its lineage root; map raw parent ids onto it.
        fun canonical(id: String): String = byId[id]?.id ?: byLineageRoot[id]?.id ?: id

        fun parentOf(id: String): String? {
            val row = rowOf(id) ?: return null
            val raw = row.forkParentId() ?: return null
            val target = canonical(raw)
            return target.takeIf { it != row.id }
        }

        var rootId: String = currentSessionId ?: return SideChatsUi()
        val walked = HashSet<String>()
        while (walked.add(rootId)) {
            rootId = parentOf(rootId) ?: break
        }
        val rootVisible = canonical(rootId)
        val rootIds =
            setOfNotNull(rootId, rootVisible, rowOf(rootId)?.id, rowOf(rootId)?.lineageRootId)
                .filter { it.isNotBlank() }
                .toSet()

        fun isInFamily(id: String): Boolean {
            var cursor = id
            val seen = HashSet<String>()
            while (seen.add(cursor)) {
                val parent = parentOf(cursor) ?: return false
                if (parent in rootIds || parent == rootVisible) return true
                cursor = parent
            }
            return false
        }

        val sideChats =
            sessions
                .asSequence()
                .filter { it.id.isNotBlank() && it.id != rootVisible }
                .filter { it.archived != true && it.hidden != true }
                .filter { isInFamily(it.id) }
                .sortedByDescending { it.last_active ?: it.started_at ?: 0.0 }
                .map { session ->
                    SideChatTab(
                        id = session.id,
                        title =
                            session.title?.trim()?.takeIf(String::isNotEmpty)
                                ?: session.display_name?.trim()?.takeIf(String::isNotEmpty)
                                ?: fallbackTitle,
                    )
                }.take(SideChatsUi.MAX_SIDE_CHATS)
                .toList()
        return SideChatsUi(rootSessionId = rootVisible, sideChats = sideChats)
    }
}
