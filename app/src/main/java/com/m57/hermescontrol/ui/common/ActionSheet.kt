package com.m57.hermescontrol.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.applock.ModalBottomSheet
import com.m57.hermescontrol.theme.AppDesign
import com.m57.hermescontrol.theme.LocalAppDesign

/**
 * Unified action sheet (design variant C): replaces the anchored pop-up menus. Opens fully, scrolls
 * when the rows do not fit, and is filled with [SheetHeader], [SheetRow] and [TonalDivider].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ActionSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    // Classic keeps its own sheet shape, surface and row/list layout even inside the card-style sheet.
    val cardStyle = LocalActionSheetCards.current && LocalAppDesign.current != AppDesign.CLASSIC
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState =
            rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            ),
        shape = if (cardStyle) RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp) else TonalDefaults.SheetShape,
        containerColor =
            if (cardStyle) {
                MaterialTheme.colorScheme.surfaceVariant
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            },
    ) {
        Column(
            modifier =
                modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(
                        start = if (cardStyle) 16.dp else 0.dp,
                        end = if (cardStyle) 16.dp else 0.dp,
                        bottom = if (cardStyle) 22.dp else 16.dp,
                    ),
            verticalArrangement = if (cardStyle) Arrangement.spacedBy(10.dp) else Arrangement.Top,
        ) {
            CompositionLocalProvider(LocalActionSheetCards provides cardStyle) {
                content()
            }
        }
    }
}
