package com.m57.hermescontrol.ui.landing

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.theme.AppDesign
import com.m57.hermescontrol.theme.LocalAppDesign
import com.m57.hermescontrol.ui.common.AppLanguageMenu
import com.m57.hermescontrol.ui.orbit.OrbitPrimaryAction
import com.m57.hermescontrol.ui.orbit.OrbitSecondaryAction

/** Entry screen in the selected app design; language is available before sign-in. */
@Composable
fun LandingScreen(
    onAuthLogin: () -> Unit,
    appLanguage: String,
    onAppLanguageChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    onConnections: () -> Unit = {},
) {
    if (LocalAppDesign.current == AppDesign.CLASSIC) {
        ClassicLandingScreen(
            onAuthLogin = onAuthLogin,
            appLanguage = appLanguage,
            onAppLanguageChange = onAppLanguageChange,
            modifier = modifier,
            onConnections = onConnections,
        )
        return
    }
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .safeDrawingPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                AppLanguageMenu(appLanguage = appLanguage, onAppLanguageChange = onAppLanguageChange) { openMenu ->
                    com.m57.hermescontrol.ui.common.HermesIconButton(
                        imageVector = Icons.Filled.Language,
                        label = stringResource(R.string.settings_item_language),
                        onClick = openMenu,
                    )
                }
            }

            // Orbit welcome (`landing`): brand mark on the accent container, „Homie", claim,
            // then the two capsule actions.
            Spacer(Modifier.height(40.dp))
            Box(
                modifier =
                    Modifier
                        .size(127.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_orbit_brand),
                    contentDescription = stringResource(R.string.orbit_brand_mark),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(76.dp),
                )
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = stringResource(R.string.landing_title),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.homie_claim),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(40.dp))
            OrbitPrimaryAction(
                text = stringResource(R.string.orbit_landing_connect),
                onClick = onAuthLogin,
                icon = Icons.Filled.ArrowForward,
            )
            Spacer(Modifier.height(12.dp))
            OrbitSecondaryAction(
                text = stringResource(R.string.orbit_landing_connections),
                onClick = onConnections,
            )
        }
    }
}
