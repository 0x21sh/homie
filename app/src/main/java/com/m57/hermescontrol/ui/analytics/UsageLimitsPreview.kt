package com.m57.hermescontrol.ui.analytics

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.data.model.ModelProvider
import com.m57.hermescontrol.data.model.ProviderUsage
import com.m57.hermescontrol.data.model.ProviderUsageAccount
import com.m57.hermescontrol.data.model.UsageWindow
import com.m57.hermescontrol.theme.AppDesign
import com.m57.hermescontrol.theme.HermesControlTheme
import java.time.Duration
import java.time.Instant

// Demo data only.

@Preview(widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun UsageLimitsClassicPreview() = LimitsPreview(AppDesign.CLASSIC)

@Preview(widthDp = 360)
@Composable
private fun UsageLimitsOrbitPreview() = LimitsPreview(AppDesign.ORBIT)

@Composable
private fun LimitsPreview(design: AppDesign) {
    val now = Instant.now()

    fun window(
        label: String,
        used: Double,
        minutes: Long,
        scope: String = "account",
    ) = UsageWindow(label, used, now.plus(Duration.ofMinutes(minutes)).toString(), scope)

    val claude =
        ProviderUsage(
            windows =
                listOf(
                    window("Current session", 42.0, 134),
                    window("Current week", 83.0, 3 * 1440 + 300),
                    window("Opus week", 100.0, 3 * 1440 + 300, "model"),
                ),
        )
    val codex =
        ProviderUsage(
            accounts =
                listOf(
                    ProviderUsageAccount(
                        label = "work",
                        windows = listOf(window("Session", 12.0, 48), window("Weekly", 94.0, 2 * 1440)),
                        state = "ready",
                    ),
                    ProviderUsageAccount(label = "", windows = emptyList(), state = "unknown"),
                ),
        )
    val state =
        UsageLimitsState(
            readings =
                listOf(
                    ProviderReading("default", ModelProvider(slug = "anthropic", name = "Anthropic", usage = claude)),
                    ProviderReading(
                        "default",
                        ModelProvider(slug = "openai-codex", name = "OpenAI Codex", usage = codex),
                    ),
                ),
        )
    HermesControlTheme(appDesign = design) {
        Surface(Modifier.fillMaxSize()) {
            Box(Modifier.statusBarsPadding().padding(16.dp)) {
                UsageLimitsSection(state, now, classic = design == AppDesign.CLASSIC)
            }
        }
    }
}
