package com.m57.hermescontrol.ui.home

import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.theme.IconDefaultFill

/**
 * Fork (homie): the classic home activity button's feed icon, design proposal 2
 * ("Ereignisliste / Feed") from `classic-activity-icon.html`: three entries, each a dot on the
 * 24x24 viewBox (cx=5, r=1.7 at cy=6/12/18) followed by a rounded bar from x=9 (h=2.8,
 * corner radius 1.4); the third bar ends at x=16 instead of x=20 so the list reads as a feed
 * instead of a reload glyph. One filled path, no stroke — the tint comes from `Icon`.
 */
internal val HomeActivityFeedIcon: ImageVector by lazy {
    val dots =
        "M6.7 6 A1.7 1.7 0 1 0 3.3 6 A1.7 1.7 0 1 0 6.7 6 Z " +
            "M6.7 12 A1.7 1.7 0 1 0 3.3 12 A1.7 1.7 0 1 0 6.7 12 Z " +
            "M6.7 18 A1.7 1.7 0 1 0 3.3 18 A1.7 1.7 0 1 0 6.7 18 Z"
    val bars =
        "M10.4 4.6 H18.6 A1.4 1.4 0 0 1 18.6 7.4 H10.4 A1.4 1.4 0 0 1 10.4 4.6 Z " +
            "M10.4 10.6 H18.6 A1.4 1.4 0 0 1 18.6 13.4 H10.4 A1.4 1.4 0 0 1 10.4 10.6 Z " +
            "M10.4 16.6 H14.6 A1.4 1.4 0 0 1 14.6 19.4 H10.4 A1.4 1.4 0 0 1 10.4 16.6 Z"
    ImageVector
        .Builder(
            name = "HomeActivityFeed",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).addPath(
            pathData = PathParser().parsePathString("$dots $bars").toNodes(),
            fill = SolidColor(IconDefaultFill),
        ).build()
}
