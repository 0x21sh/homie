package com.m57.hermescontrol.ui.sessions.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.model.LiveWorkCounts
import com.m57.hermescontrol.data.model.SessionInfo
import com.m57.hermescontrol.data.model.SessionLiveStatus
import com.m57.hermescontrol.data.model.SessionTreeItem
import com.m57.hermescontrol.data.ws.BoardLiveWork
import com.m57.hermescontrol.theme.LocalHermesStatusColors
import com.m57.hermescontrol.theme.LocalSpacing
import com.m57.hermescontrol.theme.parseProjectColor
import com.m57.hermescontrol.ui.common.Card
import com.m57.hermescontrol.ui.common.StatusBadge
import com.m57.hermescontrol.ui.common.StatusBadgeType
import com.m57.hermescontrol.ui.common.TonalDefaults
import com.m57.hermescontrol.ui.common.UnreadTimestamp
import com.m57.hermescontrol.ui.common.statusBadgeColors
import com.m57.hermescontrol.ui.sessions.SessionProject
import com.m57.hermescontrol.ui.sessions.activityEpochSeconds
import com.m57.hermescontrol.ui.sessions.sessionAge
import java.time.Instant
import java.time.ZoneId
import com.m57.hermescontrol.ui.common.HapticCheckbox as Checkbox

@Composable
fun BranchRow(
    item: SessionTreeItem,
    modifier: Modifier = Modifier,
    card: @Composable (SessionTreeItem) -> Unit,
) {
    val indent = 12.dp * minOf(item.depth, 2)
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (item.branchStem != null) {
            Text(
                text = item.branchStem,
                style = MaterialTheme.typography.labelMedium,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = indent, end = 4.dp),
            )
        }
        Box(modifier = Modifier.weight(1f)) {
            card(item)
        }
    }
}

fun sourceIcon(source: String?): ImageVector? =
    when (source?.lowercase()) {
        "telegram", "tg" -> Icons.AutoMirrored.Filled.Send
        "web", "dashboard", "webui" -> Icons.Filled.Language
        "api", "rest", "api_server" -> Icons.Filled.Code
        "cli", "terminal" -> Icons.Filled.Terminal
        else -> null
    }

fun sourceLabel(source: String?): String =
    when (source?.lowercase()) {
        null, "" -> "Unknown"
        "telegram", "tg" -> "Telegram"
        "web", "dashboard", "webui" -> "Web"
        "api", "rest", "api_server" -> "API"
        "cli", "terminal" -> "CLI"
        "tui" -> "TUI"
        "desktop" -> "Desktop"
        "acp" -> "ACP"
        "cron" -> "Cron"
        "bot_room" -> "Bot room"
        else -> source.replace('_', ' ').replaceFirstChar { it.uppercase() }
    }

fun highlightText(
    text: String,
    query: String,
    highlightBackground: Color,
    highlightForeground: Color,
): AnnotatedString =
    buildAnnotatedString {
        if (query.isBlank()) {
            append(text)
            return@buildAnnotatedString
        }
        val lowerText = text.lowercase()
        val lowerQuery = query.lowercase()
        var currentIndex = 0
        while (currentIndex < text.length) {
            val matchIndex = lowerText.indexOf(lowerQuery, currentIndex)
            if (matchIndex == -1) {
                append(text.substring(currentIndex))
                break
            }
            if (matchIndex > currentIndex) {
                append(text.substring(currentIndex, matchIndex))
            }
            withStyle(
                SpanStyle(
                    background = highlightBackground,
                    color = highlightForeground,
                    fontWeight = FontWeight.Bold,
                ),
            ) {
                append(text.substring(matchIndex, matchIndex + query.length))
            }
            currentIndex = matchIndex + query.length
        }
    }

private val ProjectDotSize = 8.dp
private val LeadingAvatarSize = 40.dp
private val LeadingIconSize = 20.dp
private val LeadingRingWidth = 2.dp
private val MetaIconSize = 14.dp

// The model gives way to the badges down to this width before they wrap to a second line.
private val FooterLeadMinWidth = 72.dp
private val WhitespaceRun = Regex("\\s+")

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SessionCard(
    session: SessionInfo,
    displayTitle: String,
    branchStem: String?,
    isFork: Boolean = false,
    forkDepth: Int = 0,
    query: String,
    isSelecting: Boolean,
    isSelected: Boolean,
    isDeleting: Boolean,
    isPinned: Boolean,
    isArchived: Boolean = false,
    historyActionsEnabled: Boolean = true,
    liveStatus: SessionLiveStatus? = null,
    liveWork: LiveWorkCounts? = null,
    project: SessionProject? = null,
    nowMillis: Long = System.currentTimeMillis(),
    shape: Shape? = null,
    highlightBackground: Color,
    highlightForeground: Color,
    onCardClick: () -> Unit,
    onToggleSelection: () -> Unit,
    onSelect: () -> Unit,
    onRename: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleArchive: () -> Unit,
    onDelete: () -> Unit,
) {
    val spacing = LocalSpacing.current
    val statusColors = LocalHermesStatusColors.current
    val palette = sessionCardPalette()
    // Fork (homie): a card waiting on the user reads "Needs input" and an open board card hides "done".
    val shownStatus = BoardLiveWork.statusShownWith(liveStatus, liveWork)
    val isUnread = shownStatus == SessionLiveStatus.DONE
    val workStatus = shownStatus.takeUnless { isUnread }
    var menuExpanded by remember { mutableStateOf(false) }
    val cardShape = shape ?: TonalDefaults.CardShape

    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("session_card_${session.id}")
                .clip(cardShape)
                .combinedClickable(
                    onClick = onCardClick,
                    onLongClick = { if (!isSelecting) menuExpanded = true },
                ),
        shape = cardShape,
        colors =
            CardDefaults.cardColors(
                containerColor =
                    if (isSelected) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f) else palette.card,
            ),
        border =
            if (isSelected) {
                BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
            } else {
                BorderStroke(TonalDefaults.Hairline, MaterialTheme.colorScheme.outlineVariant)
            },
    ) {
        Box {
            Row(
                modifier = Modifier.padding(start = spacing.md, top = 12.dp, end = spacing.md, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isSelecting) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = { onToggleSelection() },
                        modifier = Modifier.testTag("session_checkbox_${session.id}"),
                    )
                    Spacer(modifier = Modifier.width(spacing.sm))
                } else {
                    // Fork (homie): leading avatar like the home chat list; a live run rings it in its status color.
                    SessionLeadingAvatar(
                        source = session.source,
                        projectColor = project?.color,
                        ringColor =
                            workStatus?.let { status ->
                                statusBadgeColors(status.badgeType(), statusColors)?.first
                            },
                        modifier = Modifier.testTag("session_avatar_${session.id}"),
                    )
                    Spacer(modifier = Modifier.width(spacing.md))
                }

                Column(modifier = Modifier.weight(1f)) {
                    SessionCardHeader(
                        session = session,
                        project = project,
                        isFork = isFork && !isSelecting,
                        forkDepth = forkDepth,
                        isPinned = isPinned,
                        isUnread = isUnread,
                        nowMillis = nowMillis,
                        palette = palette,
                    )

                    Spacer(modifier = Modifier.height(spacing.xs))

                    Text(
                        text =
                            if (query.isNotBlank()) {
                                highlightText(displayTitle, query, highlightBackground, highlightForeground)
                            } else {
                                AnnotatedString(displayTitle)
                            },
                        style = MaterialTheme.typography.titleMedium.copy(textDirection = TextDirection.Content),
                        fontWeight = if (isUnread) FontWeight.Bold else FontWeight.SemiBold,
                        color = palette.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    val preview =
                        session.preview
                            ?.replace(WhitespaceRun, " ")
                            ?.trim()
                            .orEmpty()
                    if (preview.isNotEmpty() && preview != displayTitle) {
                        Text(
                            text = preview,
                            style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content),
                            color = palette.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("session_preview_${session.id}"),
                        )
                    }

                    Spacer(modifier = Modifier.height(spacing.xs))

                    SessionCardFooter(
                        session = session,
                        // The source icon lives in the leading avatar; while selecting it has no avatar.
                        showSource = isSelecting,
                        liveStatus = workStatus,
                        liveWork = liveWork?.takeUnless { it.isEmpty },
                        palette = palette,
                    )
                }
            }

            SessionActionMenu(expanded = menuExpanded, onDismiss = { menuExpanded = false }) {
                SessionActionItems(
                    title = session.title.orEmpty(),
                    onDismiss = { menuExpanded = false },
                    isDeleting = isDeleting,
                    onRename = onRename,
                    onDelete = onDelete,
                    onSelect = onSelect,
                    historyActionsEnabled = historyActionsEnabled,
                    isPinned = isPinned,
                    onTogglePin = onTogglePin,
                    isArchived = isArchived,
                    onToggleArchive = onToggleArchive,
                )
            }
        }
    }
}

/**
 * Fork (homie): 40dp leading circle of a history row. Shows where the chat came from (source
 * icon, else a chat glyph) on a tint of its project color, and carries the live-work ring.
 */
@Composable
private fun SessionLeadingAvatar(
    source: String?,
    projectColor: String?,
    ringColor: Color?,
    modifier: Modifier = Modifier,
) {
    val tint = remember(projectColor) { parseProjectColor(projectColor) }
    val container = tint?.copy(alpha = 0.22f) ?: MaterialTheme.colorScheme.surfaceContainerHighest
    val label = sourceLabel(source)
    Box(
        modifier =
            modifier
                .size(LeadingAvatarSize)
                .clip(CircleShape)
                .background(container)
                .then(
                    if (ringColor != null) Modifier.border(LeadingRingWidth, ringColor, CircleShape) else Modifier,
                ).clearAndSetSemantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = sourceIcon(source) ?: Icons.AutoMirrored.Outlined.Chat,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(LeadingIconSize),
        )
    }
}

/** Project (with its color dot), fork and pin markers, and the activity age on the right. */
@Composable
private fun SessionCardHeader(
    session: SessionInfo,
    project: SessionProject?,
    isFork: Boolean,
    forkDepth: Int,
    isPinned: Boolean,
    isUnread: Boolean,
    nowMillis: Long,
    palette: SessionCardPalette,
) {
    val spacing = LocalSpacing.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            val dotColor = remember(project?.color) { parseProjectColor(project?.color) }
            if (dotColor != null) {
                Box(
                    modifier =
                        Modifier
                            .size(ProjectDotSize)
                            .clip(CircleShape)
                            .background(dotColor),
                )
                Spacer(modifier = Modifier.width(spacing.sm))
            }
            Text(
                text = project?.label ?: stringResource(R.string.sessions_project_home),
                style = MaterialTheme.typography.labelMedium.copy(textDirection = TextDirection.Content),
                color = palette.secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false).testTag("session_project_${session.id}"),
            )
            if (isFork) {
                Spacer(modifier = Modifier.width(spacing.sm))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.CallSplit,
                    contentDescription = stringResource(R.string.sessions_fork_indicator),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(MetaIconSize),
                )
                if (forkDepth > 0) {
                    Spacer(modifier = Modifier.width(spacing.xs))
                    Text(
                        text = forkDepth.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            if (isPinned) {
                Spacer(modifier = Modifier.width(spacing.sm))
                Icon(
                    imageVector = Icons.Filled.PushPin,
                    contentDescription = stringResource(R.string.sessions_pinned_indicator),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(MetaIconSize),
                )
            }
        }
        Spacer(modifier = Modifier.width(spacing.md))
        val age = sessionAge(session.activityEpochSeconds(), Instant.ofEpochMilli(nowMillis), ZoneId.systemDefault())
        if (age != null) {
            val description = sessionAgeDescription(age)
            val unreadDescription = stringResource(R.string.bots_status_unread)
            val stamp = sessionAgeLabel(age)
            UnreadTimestamp(
                timestamp = stamp,
                unread = isUnread,
                color = palette.secondary,
                modifier =
                    Modifier
                        .testTag("session_age_${session.id}")
                        .semantics {
                            contentDescription = description
                            if (isUnread) stateDescription = unreadDescription
                        },
            )
        }
    }
}

/**
 * Whether the footer's badges share the first line. The model (the lead) is the part that gives
 * way: it middle-ellipsizes down to [leadMinWidth] (or its own width when shorter) before the
 * badges move to a second line. [badgesWidth] includes the gap before the badges; 0 means none.
 */
internal fun footerFitsOneLine(
    maxWidth: Int,
    leadWidth: Int,
    countWidth: Int,
    badgesWidth: Int,
    leadMinWidth: Int,
): Boolean {
    if (badgesWidth <= 0) return true
    return maxWidth - countWidth - badgesWidth >= minOf(leadWidth, leadMinWidth)
}

/** Origin, model and message count, then the hidden badge and live status. */
@Composable
private fun SessionCardFooter(
    session: SessionInfo,
    showSource: Boolean,
    liveStatus: SessionLiveStatus?,
    liveWork: LiveWorkCounts?,
    palette: SessionCardPalette,
) {
    val spacing = LocalSpacing.current
    val messageCount = session.message_count ?: 0
    val model = session.model?.trim().orEmpty()
    val srcIcon = sourceIcon(session.source)
    val hasBadges = session.hidden == true || liveStatus != null || liveWork != null

    Layout(
        contents =
            listOf(
                {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (srcIcon != null && showSource) {
                            Icon(
                                imageVector = srcIcon,
                                contentDescription = sourceLabel(session.source),
                                tint = palette.secondary,
                                modifier = Modifier.size(MetaIconSize),
                            )
                            Spacer(modifier = Modifier.width(spacing.sm))
                        }
                        if (model.isNotEmpty()) {
                            Text(
                                text = model,
                                style =
                                    MaterialTheme.typography.labelMedium.copy(
                                        textDirection = TextDirection.Content,
                                    ),
                                color = palette.secondary,
                                maxLines = 1,
                                overflow = TextOverflow.MiddleEllipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Text(
                                text = " · ",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.secondary,
                            )
                        }
                    }
                },
                {
                    Text(
                        text = pluralStringResource(R.plurals.sessions_card_message_count, messageCount, messageCount),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.secondary,
                        maxLines = 1,
                        modifier = Modifier.testTag("session_footer_count_${session.id}"),
                    )
                },
                {
                    if (hasBadges) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (session.hidden == true) {
                                StatusBadge(
                                    text = stringResource(R.string.sessions_hidden_badge),
                                    status = StatusBadgeType.NEUTRAL,
                                )
                            }
                            if (liveStatus != null) {
                                SessionLiveStatusIndicator(
                                    liveStatus = liveStatus,
                                    sessionId = session.id,
                                )
                            }
                            if (liveWork != null) {
                                SessionLiveWorkIndicator(counts = liveWork, sessionId = session.id)
                            }
                        }
                    }
                },
            ),
    ) { (leadMeasurables, countMeasurables, badgeMeasurables), constraints ->
        val maxWidth = constraints.maxWidth
        val loose = Constraints(maxWidth = maxWidth)
        val gap = spacing.sm.roundToPx()
        val lineGap = spacing.xs.roundToPx()

        val count = countMeasurables.first().measure(loose)
        val badges = badgeMeasurables.firstOrNull()?.measure(loose)
        val lead = leadMeasurables.firstOrNull()
        val leadNatural = lead?.maxIntrinsicWidth(Constraints.Infinity) ?: 0
        val badgesSpace = badges?.let { it.width + gap } ?: 0
        val oneLine =
            footerFitsOneLine(
                maxWidth = maxWidth,
                leadWidth = leadNatural,
                countWidth = count.width,
                badgesWidth = badgesSpace,
                leadMinWidth = FooterLeadMinWidth.roundToPx(),
            )
        val leadRoom = (maxWidth - count.width - if (oneLine) badgesSpace else 0).coerceAtLeast(0)
        val leadPlaceable = lead?.measure(Constraints(maxWidth = minOf(leadNatural, leadRoom)))

        val firstLineHeight =
            maxOf(leadPlaceable?.height ?: 0, count.height, if (oneLine) badges?.height ?: 0 else 0)
        val height = firstLineHeight + if (!oneLine && badges != null) lineGap + badges.height else 0
        val width = if (constraints.hasBoundedWidth) maxWidth else constraints.minWidth

        layout(width, height) {
            var x = 0
            leadPlaceable?.let {
                it.placeRelative(x, (firstLineHeight - it.height) / 2)
                x += it.width
            }
            count.placeRelative(x, (firstLineHeight - count.height) / 2)
            x += count.width
            badges?.let {
                if (oneLine) {
                    it.placeRelative(x + gap, (firstLineHeight - it.height) / 2)
                } else {
                    it.placeRelative(0, firstLineHeight + lineGap)
                }
            }
        }
    }
}
