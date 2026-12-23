package com.m57.hermescontrol.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

/**
 * Spacing tokens on the M3 4 dp grid.
 *
 * | Token | Value  | Use case                                   |
 * |-------|--------|-------------------------------------------|
 * | xs    | 2 dp   | Icon fine-tuning only                      |
 * | sm    | 8 dp   | Closely related elements, button groups    |
 * | md    | 12 dp  | Small card padding, row gap                |
 * | lg    | 16 dp  | Screen edge (compact), card padding        |
 * | xl    | 24 dp  | Between sections, dialog padding           |
 * | xxl   | 32 dp  | Large header spacing                       |
 *
 * Access in composables via `LocalSpacing.current` or the [Spacing] object.
 */
object Spacing {
    val xs = 2.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

/** Alias for backwards-compatibility — existing `Spacing.xs` calls still work. */
val SpacingDefaults = Spacing

val LocalSpacing = staticCompositionLocalOf { Spacing }
