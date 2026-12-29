package com.m57.hermescontrol.ui.bots.group

import com.m57.hermescontrol.data.model.BotAvatarMeta
import java.util.UUID

/**
 * Lightweight tool execution indicator for group chat turns.
 */
data class GroupChatToolCall(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val summary: String? = null,
    val isRunning: Boolean = false,
    val command: String? = null,
    val output: String? = null,
    val exitCode: Int? = null,
    val isError: Boolean = false,
)

/**
 * Single message entry in a multi-agent group room.
 */
data class GroupChatMessage(
    val id: String,
    val senderName: String,
    val senderDisplayName: String,
    val isUser: Boolean,
    val avatarMeta: BotAvatarMeta? = null,
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isStreaming: Boolean = false,
    val thread: String? = null,
    val isSystem: Boolean = false,
    val isPass: Boolean = false,
    val toolCalls: List<GroupChatToolCall> = emptyList(),
    val tokenCount: Int? = null,
    val tps: Double? = null,
)

const val STOPPED_SYSTEM_TEXT = "Discussion stopped"
const val CAPPED_SYSTEM_TEXT = "Discussion paused (turn limit reached) — reply to continue"
