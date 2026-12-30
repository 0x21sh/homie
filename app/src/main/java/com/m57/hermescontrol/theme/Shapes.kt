package com.m57.hermescontrol.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * Unified shape system — on a 4 dp grid.
 *
 * | Token        | Radius | Use case                              |
 * |--------------|--------|---------------------------------------|
 * | extraSmall   | 4 dp   | Text fields, snackbars (M3 defaults)  |
 * | small        | 8 dp   | Text fields, small cards, small FAB   |
 * | medium       | 12 dp  | Standard cards, list rows, dialogs    |
 * | large        | 20 dp  | Grouped tonal cards                   |
 * | extraLarge   | 28 dp  | Bottom sheets, feature cards         |
 */
val HermesShapes =
    Shapes(
        extraSmall = RoundedCornerShape(4.dp),
        small = RoundedCornerShape(8.dp),
        medium = RoundedCornerShape(12.dp),
        large = RoundedCornerShape(20.dp),
        extraLarge = RoundedCornerShape(28.dp),
    )
