package com.m57.hermescontrol.ui.bots

import android.app.Application
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.theme.HermesControlTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class, qualifiers = "de-w360dp-h800dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ProfileAccentPickerRemovedTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun editSheetPointsToTheGlobalSettingInsteadOfAPicker() {
        compose.setContent {
            HermesControlTheme {
                EditBotBottomSheet(
                    bot = ProfileInfo(name = "scout"),
                    onDismiss = {},
                    onSave = { _, _, _, _ -> },
                    onDelete = {},
                    state = BotsUiState(),
                    onChangeIcon = {},
                )
            }
        }

        compose.onNodeWithTag("bot_accent_moved_hint").performScrollTo().assertExists()
        compose.onNodeWithTag("bot_color_#314B92").assertDoesNotExist()
        compose.onNodeWithTag("accent_#314B92").assertDoesNotExist()
    }
}
