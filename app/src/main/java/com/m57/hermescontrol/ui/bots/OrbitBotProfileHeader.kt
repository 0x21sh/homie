package com.m57.hermescontrol.ui.bots

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.ui.common.BotAvatar

/**
 * Fork (homie): Orbit portrait header from `docs/design/orbit/Homie-Orbit.html` (`profile`):
 * previous / next avatar buttons around the centred 98dp avatar, the bot's name as heading, its
 * description and an "Bearbeiten" link. Same [onSelect]/[switching] contract as
 * [BotProfileCarousel].
 */
@Composable
internal fun OrbitBotProfileHeader(
    items: List<BotCarouselItem>,
    activeName: String,
    switching: Boolean,
    onSelect: (String) -> Unit,
    onEdit: (() -> Unit)?,
) {
    val shown = items.firstOrNull { it.name == activeName } ?: items.firstOrNull() ?: return
    val (previous, next) = orbitProfileNeighbours(items.map { it.name }, activeName)
    val enabled = !switching && items.size > 1

    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            val previousItem = items.firstOrNull { it.name == previous }
            OrbitNeighbourAvatar(
                item = previousItem,
                enabled = enabled,
                onClick = { previous?.let(onSelect) },
                testTag = "bot_profile_prev",
            )
            BotAvatar(
                name = shown.title,
                avatar = shown.avatar?.copy(shape = "circle"),
                contentDescription = shown.title,
                size = 98.dp,
                showPresence = false,
                mobileIcon = shown.icon,
                defaultLogo = shown.defaultLogo,
                backgroundColor = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.testTag("bot_profile_avatar"),
            )
            val nextItem = items.firstOrNull { it.name == next }
            OrbitNeighbourAvatar(
                item = nextItem,
                enabled = enabled,
                onClick = { next?.let(onSelect) },
                testTag = "bot_profile_next",
            )
        }
        Text(
            text = shown.title,
            modifier = Modifier.semantics { heading() }.testTag("bot_profile_name"),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        shown.role?.takeIf { it.isNotBlank() }?.let { role ->
            Text(
                text = role,
                modifier = Modifier.padding(horizontal = 24.dp).testTag("bot_profile_role"),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (onEdit != null) {
            Text(
                text = stringResource(R.string.orbit_profile_edit) + " ›",
                modifier =
                    Modifier
                        .clip(CircleShape)
                        .clickable(enabled = shown.name == activeName, role = Role.Button, onClick = onEdit)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun OrbitNeighbourAvatar(
    item: BotCarouselItem?,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier =
            Modifier
                .size(46.dp)
                .clip(CircleShape)
                .clickable(enabled = enabled && item != null, role = Role.Button, onClick = onClick)
                .then(if (item == null || !enabled) Modifier.alpha(0.35f) else Modifier)
                .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        if (item != null) {
            BotAvatar(
                name = item.title,
                avatar = item.avatar?.copy(shape = "circle"),
                contentDescription = item.title,
                size = 38.dp,
                showPresence = false,
                mobileIcon = item.icon,
                defaultLogo = item.defaultLogo,
                backgroundColor = scheme.surfaceContainer,
            )
        }
    }
}

/**
 * Previous and next profile names for the portrait switcher, wrapping around the list; both null
 * when there is no neighbour (single bot or unknown active name).
 */
internal fun orbitProfileNeighbours(
    names: List<String>,
    activeName: String,
): Pair<String?, String?> {
    val index = names.indexOf(activeName)
    if (index < 0 || names.size < 2) return null to null
    val previous = names[(index - 1 + names.size) % names.size]
    val next = names[(index + 1) % names.size]
    return previous to next
}
