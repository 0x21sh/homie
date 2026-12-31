package com.m57.hermescontrol.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.theme.AppDesign
import com.m57.hermescontrol.theme.LocalAppDesign

private const val DISABLED_ALPHA = 0.38f

/**
 * Fork (homie): bot chats action sheet — sheet on `surfaceVariant` (DarkCanvasLow) with card rows.
 * Provide `true` around [ActionSheet] content; default `false` keeps every other sheet unchanged.
 */
val LocalActionSheetCards = compositionLocalOf { false }

/**
 * Fork (homie): building blocks of design system variant C ("Google Tonal Cards",
 * HOMIE_DESIGN_SYSTEM.md). Screens compose these instead of picking their own shapes and colors.
 * Every color comes from [MaterialTheme.colorScheme]; the values live in theme/Color.kt.
 */
object TonalDefaults {
    private val ClassicCardShape = RoundedCornerShape(18.dp)
    private val OrbitTonalCardShape = RoundedCornerShape(20.dp)
    private val ClassicSheetShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    private val OrbitTonalSheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    private val ClassicDialogShape = RoundedCornerShape(24.dp)
    private val ClassicChipShape = RoundedCornerShape(8.dp)

    /** Card radius: 18dp in the Classic design, 20dp in the new designs. */
    val CardRadius: Dp
        @Composable get() = if (LocalAppDesign.current == AppDesign.CLASSIC) 18.dp else 20.dp
    val CardShape: Shape
        @Composable get() = if (LocalAppDesign.current == AppDesign.CLASSIC) ClassicCardShape else OrbitTonalCardShape
    val SheetShape: Shape
        @Composable get() = if (LocalAppDesign.current == AppDesign.CLASSIC) ClassicSheetShape else OrbitTonalSheetShape
    val DialogShape: Shape
        @Composable
        get() = if (LocalAppDesign.current == AppDesign.CLASSIC) ClassicDialogShape else RoundedCornerShape(28.dp)
    val FieldShape = RoundedCornerShape(12.dp)
    val ChipShape: Shape
        @Composable get() =
            if (LocalAppDesign.current ==
                AppDesign.CLASSIC
            ) {
                ClassicChipShape
            } else {
                RoundedCornerShape(12.dp)
            }
    val SheetRowShape = RoundedCornerShape(12.dp)
    val PagePadding = 16.dp
    val GroupSpacing = 16.dp
    val SheetRowHeight = 48.dp
    val Hairline = 1.dp

    /**
     * Tonal text style: size/weight/spacing are the caller's, the family is always the app font
     * from [MaterialTheme.typography] (a bare [TextStyle] would fall back to the platform font).
     */
    @Composable
    private fun tonalTextStyle(
        size: TextUnit,
        weight: FontWeight,
        lineHeight: TextUnit = TextUnit.Unspecified,
        letterSpacing: TextUnit = TextUnit.Unspecified,
    ): TextStyle =
        TextStyle(
            fontFamily = MaterialTheme.typography.bodyMedium.fontFamily,
            fontSize = size,
            fontWeight = weight,
            lineHeight = lineHeight,
            letterSpacing = letterSpacing,
        )

    /** Top-bar title: 20/26sp SemiBold in the new designs, Classic's 20sp Medium. Scales with font scale. */
    val TopBarTitle: TextStyle
        @Composable
        get() =
            if (LocalAppDesign.current == AppDesign.CLASSIC) {
                tonalTextStyle(20.sp, FontWeight.Medium, letterSpacing = (-0.01).em)
            } else {
                tonalTextStyle(20.sp, FontWeight.SemiBold, lineHeight = 26.sp, letterSpacing = (-0.015).em)
            }
    val SectionLabel: TextStyle
        @Composable
        get() =
            if (LocalAppDesign.current == AppDesign.CLASSIC) {
                tonalTextStyle(12.sp, FontWeight.Medium, letterSpacing = 0.02.em)
            } else {
                tonalTextStyle(13.sp, FontWeight.SemiBold, lineHeight = 18.sp)
            }
    val DialogTitle: TextStyle
        @Composable
        get() = tonalTextStyle(18.sp, FontWeight.Medium, lineHeight = 24.sp)
    val SheetTitle: TextStyle
        @Composable
        get() = tonalTextStyle(16.sp, FontWeight.Medium)

    /** [SheetHeader] padding inside a column that already has the 16dp page padding. */
    val InsetSheetHeader = PaddingValues(start = 4.dp, bottom = 4.dp)
    val Meta: TextStyle
        @Composable
        get() = tonalTextStyle(11.5.sp, FontWeight.Medium)
}

/** Section label above a [TonalCardGroup]: 13/18sp SemiBold in the secondary ink token. */
@Composable
fun TonalSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier = modifier.padding(start = 4.dp, bottom = 6.dp).semantics { heading() },
        style = TonalDefaults.SectionLabel,
        color =
            if (LocalAppDesign.current == AppDesign.CLASSIC) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
    )
}

/**
 * The tonal card container: `surfaceContainer`, 20dp radius, 1dp `outlineVariant` contour.
 * [borderColor] overrides the contour when the card carries a state (e.g. an attention card).
 */
@Composable
fun TonalCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    borderColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val border = BorderStroke(TonalDefaults.Hairline, borderColor ?: MaterialTheme.colorScheme.outlineVariant)
    val cardShape = TonalDefaults.CardShape
    val body: @Composable () -> Unit = { Column(Modifier.fillMaxWidth(), content = content) }
    if (onClick != null) {
        val haptic = rememberHapticClick()
        Surface(
            onClick = {
                haptic()
                onClick()
            },
            modifier = modifier.fillMaxWidth(),
            shape = cardShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = border,
            content = body,
        )
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = cardShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = border,
            content = body,
        )
    }
}

/** Hairline between rows of one group (never a doubled border). */
@Composable
fun TonalDivider(modifier: Modifier = Modifier) {
    if (LocalActionSheetCards.current) return
    HorizontalDivider(
        modifier = modifier,
        thickness = TonalDefaults.Hairline,
        color = MaterialTheme.colorScheme.outlineVariant,
    )
}

/** Optional section label plus one tonal card with rows separated by hairlines. */
@Composable
fun TonalCardGroup(
    modifier: Modifier = Modifier,
    title: String? = null,
    rows: List<@Composable () -> Unit>,
) {
    Column(modifier.fillMaxWidth()) {
        if (title != null) TonalSectionLabel(title)
        TonalCard {
            rows.forEachIndexed { index, row ->
                if (index > 0) TonalDivider()
                row()
            }
        }
    }
}

/** Status pill: active, inactive/paused, needs attention or error, 11sp Medium on a circle shape. */
enum class PillTone { Active, Neutral, Attention, Error }

@Composable
fun StatusPill(
    text: String,
    modifier: Modifier = Modifier,
    tone: PillTone = PillTone.Active,
) {
    val scheme = MaterialTheme.colorScheme
    val (container, content) = tone.colors(scheme)
    Text(
        text = text,
        modifier =
            modifier
                .clip(CircleShape)
                .background(container)
                .padding(horizontal = 10.dp, vertical = 3.dp),
        style =
            TextStyle(
                fontFamily = MaterialTheme.typography.bodyMedium.fontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
            ),
        color = content,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

internal fun PillTone.colors(scheme: ColorScheme): Pair<Color, Color> =
    when (this) {
        PillTone.Active -> scheme.primaryContainer to scheme.onPrimaryContainer
        PillTone.Neutral -> scheme.surfaceContainerHigh to scheme.onSurfaceVariant
        PillTone.Attention -> scheme.surfaceContainerHighest to scheme.onSurface
        PillTone.Error -> scheme.errorContainer to scheme.onErrorContainer
    }

/** Neutral filter chip: inactive = 1dp outline, active = primaryContainer. No per-bot colors. */
@Composable
fun TonalFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier =
            modifier
                .heightIn(min = 32.dp)
                .clip(TonalDefaults.ChipShape)
                .then(
                    if (selected) {
                        Modifier.background(scheme.primaryContainer)
                    } else {
                        Modifier.border(TonalDefaults.Hairline, scheme.outline, TonalDefaults.ChipShape)
                    },
                ).clickable(role = Role.Tab, onClick = onClick)
                .semantics { this.selected = selected }
                .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        leading?.invoke()
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Drag handle of every modal bottom sheet: 34 × 4dp in `outline`. */
@Composable
fun TonalDragHandle(modifier: Modifier = Modifier) {
    Box(
        modifier
            .padding(top = 10.dp, bottom = 6.dp)
            .size(width = 34.dp, height = 4.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.outline),
    )
}

/** Title row of a modal bottom sheet: title left (16sp Medium), close/cancel right. */
@Composable
fun SheetHeader(
    title: String,
    onClose: (() -> Unit)?,
    modifier: Modifier = Modifier,
    closeContentDescription: String? = null,
    contentPadding: PaddingValues = PaddingValues(start = 20.dp, end = 8.dp, bottom = 4.dp),
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    if (LocalActionSheetCards.current) {
        Row(
            modifier = modifier.fillMaxWidth().padding(start = 2.dp, end = 0.dp, top = 6.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                modifier = Modifier.weight(1f).semantics { heading() },
                style =
                    TextStyle(
                        fontFamily = MaterialTheme.typography.bodyMedium.fontFamily,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            actions?.invoke(this)
            if (onClose != null) {
                HermesIconButton(
                    imageVector = Icons.Filled.Close,
                    label = closeContentDescription ?: stringResource(R.string.action_close),
                    onClick = onClose,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        return
    }
    Row(
        modifier = modifier.fillMaxWidth().padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f).semantics { heading() },
            style = TonalDefaults.SheetTitle,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        actions?.invoke(this)
        if (onClose != null) {
            HermesIconButton(
                imageVector = Icons.Filled.Close,
                label = closeContentDescription ?: stringResource(R.string.action_close),
                onClick = onClose,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Spacer(Modifier.height(48.dp))
        }
    }
}

/**
 * One choice in a sheet: 48dp, 12dp radius. Selected = primaryContainer + check;
 * destructive = error color (place it last, after a [TonalDivider]).
 */
@Composable
fun SheetRow(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    leading: (@Composable () -> Unit)? = null,
    supporting: String? = null,
    selected: Boolean = false,
    destructive: Boolean = false,
    enabled: Boolean = true,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    if (LocalActionSheetCards.current) {
        CardSheetRow(label, onClick, modifier, icon, leading, supporting, destructive, enabled, trailing)
        return
    }
    val scheme = MaterialTheme.colorScheme
    val tint: Color =
        when {
            destructive -> scheme.error
            selected -> scheme.onPrimaryContainer
            else -> scheme.onSurface
        }
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
                .heightIn(min = TonalDefaults.SheetRowHeight)
                .clip(TonalDefaults.SheetRowShape)
                .background(if (selected) scheme.primaryContainer else Color.Transparent)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .semantics { this.selected = selected }
                .alpha(if (enabled) 1f else DISABLED_ALPHA)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            leading != null -> {
                leading()
                Spacer(Modifier.width(14.dp))
            }

            icon != null -> {
                Icon(
                    icon,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = if (destructive || selected) tint else scheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(14.dp))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = tint,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (supporting != null) {
                Text(
                    text = supporting,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailing?.invoke(this)
        if (selected) {
            Icon(
                Icons.Filled.Check,
                contentDescription = null,
                modifier = Modifier.padding(start = 8.dp).size(20.dp),
                tint = scheme.onPrimaryContainer,
            )
        }
    }
}

/** Fork (homie): card-styled sheet row for the bot chats action sheet — 14dp card, 14/16 padding. */
@Composable
private fun CardSheetRow(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier,
    icon: ImageVector?,
    leading: (@Composable () -> Unit)?,
    supporting: String?,
    destructive: Boolean,
    enabled: Boolean,
    trailing: (@Composable RowScope.() -> Unit)?,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    val tint = if (destructive) scheme.error else scheme.onSurface
    val highlight = scheme.onSurface.copy(alpha = 0.05f)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(shape)
                .background(scheme.surfaceContainerHigh)
                .border(1.dp, scheme.outlineVariant, shape)
                .drawBehind {
                    drawRect(highlight, topLeft = Offset.Zero, size = Size(size.width, 1.dp.toPx()))
                }.clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .alpha(if (enabled) 1f else DISABLED_ALPHA)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            leading != null -> {
                leading()
                Spacer(Modifier.width(14.dp))
            }

            icon != null -> {
                Icon(
                    icon,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp),
                    tint = if (destructive) scheme.error else scheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(14.dp))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = label,
                style =
                    TextStyle(
                        fontFamily = MaterialTheme.typography.bodyMedium.fontFamily,
                        fontSize = 15.sp,
                    ),
                color = tint,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (supporting != null) {
                Text(
                    text = supporting,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailing?.invoke(this)
    }
}

/** Key/value info in a dialog: a clean two-column grid, values wrap instead of breaking words. */
@Composable
fun KeyValueGrid(
    entries: List<Pair<String, String>>,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        entries.forEach { (key, value) ->
            Row(Modifier.fillMaxWidth()) {
                Text(
                    text = key,
                    modifier = Modifier.weight(0.38f).padding(end = 12.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = value,
                    modifier = Modifier.weight(0.62f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
