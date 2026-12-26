package com.m57.hermescontrol.ui.settings.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.m57.hermescontrol.R
import com.m57.hermescontrol.theme.ChatBubbleStyle
import com.m57.hermescontrol.theme.DEFAULT_CUSTOM_ACCENT_RGB

internal val accentSwatches =
    listOf(
        R.string.settings_custom_accent_violet to DEFAULT_CUSTOM_ACCENT_RGB,
        R.string.settings_custom_accent_blue to 0x2868BC,
        R.string.settings_custom_accent_teal to 0x008477,
        R.string.settings_custom_accent_amber to 0xCA7900,
        R.string.settings_custom_accent_rose to 0xB94767,
    )

@Composable
internal fun ChatBubbleStyle.label(): String =
    stringResource(
        when (this) {
            ChatBubbleStyle.SOLID -> R.string.settings_chat_bubble_solid
            ChatBubbleStyle.SOFT -> R.string.settings_chat_bubble_soft
            ChatBubbleStyle.NEUTRAL -> R.string.settings_chat_bubble_neutral
        },
    )
