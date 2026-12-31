package com.m57.hermescontrol.ui.orbit

import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.theme.IconMaskFill

/**
 * Fork (homie): Orbit's Agenten tab icon, design variant A3 from
 * `docs/design/orbit/Homie-Orbit.html` (`#i-bot`): a filled disc (r=9.2 on the 24x24 viewBox)
 * with two cut-out oval eyes that look slightly up and to the right. Both eyes are rotated -18°;
 * the holes come from [PathFillType.EvenOdd], so the disc is one path and tint follows the tab.
 */
internal val OrbitAgentTabIcon: ImageVector by lazy {
    val eyes =
        "M12.722 9.806 C13.165 11.171 12.844 12.5 12.003 12.773 " +
            "C11.163 13.046 10.122 12.16 9.678 10.794 " +
            "C9.235 9.429 9.556 8.1 10.397 7.827 " +
            "C11.237 7.554 12.278 8.44 12.722 9.806 Z " +
            "M16.684 8.883 C17.059 10.038 16.789 11.162 16.08 11.392 " +
            "C15.371 11.623 14.492 10.873 14.116 9.717 " +
            "C13.741 8.562 14.011 7.438 14.72 7.208 " +
            "C15.429 6.977 16.308 7.727 16.684 8.883 Z"
    val disc =
        "M21.2 12 C21.2 17.081 17.081 21.2 12 21.2 " +
            "C6.919 21.2 2.8 17.081 2.8 12 " +
            "C2.8 6.919 6.919 2.8 12 2.8 " +
            "C17.081 2.8 21.2 6.919 21.2 12 Z"
    ImageVector
        .Builder(
            name = "OrbitAgentTab",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).addPath(
            pathData = PathParser().parsePathString("$disc $eyes").toNodes(),
            pathFillType = PathFillType.EvenOdd,
            fill = SolidColor(IconMaskFill),
        ).build()
}
