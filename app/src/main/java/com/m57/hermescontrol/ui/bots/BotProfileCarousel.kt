package com.m57.hermescontrol.ui.bots

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.model.BotAvatarMeta
import com.m57.hermescontrol.data.model.BotIcon
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.ui.common.BotAvatar
import com.m57.hermescontrol.ui.common.TonalDefaults
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue
import kotlin.math.sign
import com.m57.hermescontrol.ui.common.ExpressiveFilledTonalButton as FilledTonalButton

private const val AVATAR_SIZE = 104f
private val AvatarSize = AVATAR_SIZE.dp
private val MaxPageWidth = 220.dp
private const val PAGE_WIDTH_FRACTION = 0.46f
private const val NEIGHBOUR_SCALE = 0.6f
private const val NEIGHBOUR_ALPHA = 0.6f

/** Centre distance in dp from the active avatar to its neighbour, and between two neighbours. */
private const val ACTIVE_PITCH = 88f
private const val NEIGHBOUR_PITCH = 66f
private const val MAX_DOTS = 20

/** One page of the [BotProfileCarousel]. [name] is the profile id, [title] what the user reads. */
internal data class BotCarouselItem(
    val name: String,
    val title: String,
    val avatar: BotAvatarMeta?,
    val icon: BotIcon?,
    val defaultLogo: Boolean = false,
    val role: String? = null,
)

/** Size factor of an avatar [distance] pages away from the middle. */
internal fun carouselScale(distance: Float): Float = lerp(1f, NEIGHBOUR_SCALE, distance.absoluteValue.coerceAtMost(1f))

/** Where the centre of an avatar [distance] pages away from the middle is drawn, in dp. */
internal fun carouselOffset(distance: Float): Float {
    val pages = distance.absoluteValue
    val offset = if (pages <= 1f) pages * ACTIVE_PITCH else ACTIVE_PITCH + (pages - 1f) * NEIGHBOUR_PITCH
    return offset * distance.sign
}

/** Diameter in dp of a full-circle avatar [distance] pages away from the middle. */
internal fun carouselDiameter(distance: Float): Float = AVATAR_SIZE * carouselScale(distance)

/** A profile switch started by the carousel: away from [from], towards the profile [target]. */
internal data class BotCarouselSwitch(
    val from: DataScope,
    val target: String,
) {
    /** True while [scope] is one of the two ends of this switch, on the same connection. */
    fun covers(scope: DataScope): Boolean =
        scope == from ||
            (scope.activeProfileId == target && scope.connectionOwner() == from.connectionOwner())
}

/**
 * Profiles to swipe through: hidden ones stay out unless active. The order must not depend on the
 * active profile or on recent activity, otherwise the pages would move under the user's finger.
 */
internal fun BotsUiState.carouselProfiles(activeName: String): List<ProfileInfo> =
    profiles
        .filter { it.name == activeName || (!it.isHidden && it.name !in hiddenProfiles) }
        .sortedWith(
            compareByDescending<ProfileInfo> { it.is_default == true }
                .thenByDescending { it.name in pinnedProfiles },
        )

/**
 * Fork (homie): head of the bot profile. The active avatar sits large in the middle, its neighbours
 * stand close beside it. The pages stay wide, so one swipe moves one bot; only the drawing is pulled
 * together ([carouselOffset]). Tapping a neighbour scrolls to it, so tap and swipe share one path:
 * settling on another page calls [onSelect]; while [switching] the pager is frozen. When a switch ends
 * without [activeName] following, the pager slides back by itself. [finishedSwitches] counts ended
 * switches: one refused at once flips [switching] on and off within a single frame, which composition
 * never sees.
 */
@Composable
internal fun BotProfileCarousel(
    items: List<BotCarouselItem>,
    activeName: String,
    switching: Boolean,
    finishedSwitches: Int,
    onSelect: (String) -> Unit,
    onEdit: (() -> Unit)?,
) {
    val names = items.map { it.name }
    val activeIndex = names.indexOf(activeName).coerceAtLeast(0)
    // Not saveable on purpose: a restored page could differ from the active profile and switch unasked.
    val pager = remember(names) { PagerState(currentPage = activeIndex) { names.size } }
    val select by rememberUpdatedState(onSelect)
    val active by rememberUpdatedState(activeName)
    val frozen by rememberUpdatedState(switching)
    val tapScope = rememberCoroutineScope()

    LaunchedEffect(pager) {
        snapshotFlow { pager.isScrollInProgress to pager.settledPage }.collect { (scrolling, page) ->
            val name = names.getOrNull(page)
            if (!scrolling && !frozen && name != null && name != active) select(name)
        }
    }
    LaunchedEffect(pager, activeIndex, switching, finishedSwitches) {
        if (!switching && pager.settledPage != activeIndex) pager.animateScrollToPage(activeIndex)
    }

    val shown = items.getOrNull(pager.currentPage) ?: return
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            // Reaches over the page padding, so a long row is cut by the screen edge.
            val width = maxWidth + TonalDefaults.PagePadding * 2
            val pageWidth = (width * PAGE_WIDTH_FRACTION).coerceIn(AvatarSize, MaxPageWidth)
            HorizontalPager(
                state = pager,
                modifier = Modifier.requiredWidth(width).testTag("bot_profile_carousel"),
                contentPadding = PaddingValues(horizontal = (width - pageWidth) / 2),
                pageSize = PageSize.Fixed(pageWidth),
                // Avatars are drawn closer than their pages, so more of them fit than the pager knows.
                beyondViewportPageCount = (width / 2 / NEIGHBOUR_PITCH.dp).toInt() + 1,
                userScrollEnabled = !switching && items.size > 1,
                key = { names[it] },
            ) { page ->
                val item = items[page]
                // Only neighbours react; the tap target follows the drawn avatar, not the wide page.
                val tappable = page != pager.currentPage
                val tap =
                    if (tappable) {
                        Modifier
                            .clip(CircleShape)
                            .clickable(enabled = !switching, role = Role.Button) {
                                tapScope.launch { pager.animateScrollToPage(page) }
                            }.semantics { contentDescription = item.title }
                    } else {
                        Modifier
                    }
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    BotAvatar(
                        name = item.title,
                        avatar = item.avatar?.copy(shape = "circle"),
                        modifier =
                            Modifier
                                .graphicsLayer {
                                    // Negative before the middle, positive after it.
                                    val distance = pager.getOffsetDistanceInPages(page)
                                    val scale = carouselScale(distance)
                                    scaleX = scale
                                    scaleY = scale
                                    alpha = lerp(1f, NEIGHBOUR_ALPHA, distance.absoluteValue.coerceAtMost(1f))
                                    translationX =
                                        (carouselOffset(distance).dp.toPx() - pageWidth.toPx() * distance) * direction
                                }.then(tap),
                        // The tappable wrapper names the bot itself, for pack icons too.
                        contentDescription = if (tappable) null else item.title,
                        size = AvatarSize,
                        showPresence = false,
                        mobileIcon = item.icon,
                        defaultLogo = item.defaultLogo,
                        // Canvas colour, not primaryContainer (= chat bubble colour in this theme).
                        backgroundColor = MaterialTheme.colorScheme.background,
                    )
                }
            }
        }
        if (items.size in 2..MAX_DOTS) CarouselDots(count = items.size, selected = pager.currentPage)
        Text(
            text = shown.title,
            modifier = Modifier.semantics { heading() }.testTag("bot_profile_name"),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        shown.role
            ?.takeIf {
                it.isNotBlank() &&
                    com.m57.hermescontrol.theme.LocalAppDesign.current !=
                    com.m57.hermescontrol.theme.AppDesign.CLASSIC
            }?.let { role ->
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
            // The editor is a bottom sheet, which vibrates itself when it opens. It always edits the
            // active bot, so it waits until the shown one is active.
            FilledTonalButton(onClick = onEdit, enabled = shown.name == activeName, shape = CircleShape) {
                Text(stringResource(R.string.grouped_edit))
            }
        }
    }
}

/** Page position in the style of the unread dot on Home (8dp accent circle). */
@Composable
private fun CarouselDots(
    count: Int,
    selected: Int,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.testTag("bot_profile_carousel_dots"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(count) { index ->
            key(index) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (index == selected) scheme.primary else scheme.outlineVariant),
                )
            }
        }
    }
}
