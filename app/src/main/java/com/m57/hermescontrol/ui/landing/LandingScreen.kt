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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Dns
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.theme.AppDesign
import com.m57.hermescontrol.theme.HomeInk
import com.m57.hermescontrol.theme.LocalAppDesign
import com.m57.hermescontrol.ui.bots.botAccentColor
import com.m57.hermescontrol.ui.common.AppLanguageMenu
import com.m57.hermescontrol.ui.orbit.OrbitPrimaryAction
import com.m57.hermescontrol.ui.orbit.OrbitSecondaryAction
import com.m57.hermescontrol.ui.common.ExpressiveButton as Button
import com.m57.hermescontrol.ui.common.ExpressiveOutlinedButton as OutlinedButton
import com.m57.hermescontrol.ui.common.ExpressiveTextButton as TextButton

/** Hero title of the onboarding screen: 28/34sp Bold, slightly tightened per the Halo spec. */
private val LandingTitleStyle: TextStyle
    @Composable
    get() =
        MaterialTheme.typography.headlineLarge.copy(
            fontSize = 28.sp,
            lineHeight = 34.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.025).em,
        )

/**
 * Fork (homie): Halo onboarding. Centered hero avatar on the canvas, the claim
 * „Your bots. Your Homies.“, then one tonal card with the sign-in action and the saved
 * connections below it. Language choice stays reachable before the first sign-in.
 */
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
            val orbit = LocalAppDesign.current == AppDesign.ORBIT
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                AppLanguageMenu(appLanguage = appLanguage, onAppLanguageChange = onAppLanguageChange) { openMenu ->
                    if (orbit) {
                        com.m57.hermescontrol.ui.common.HermesIconButton(
                            imageVector = Icons.Filled.Language,
                            label = stringResource(R.string.settings_item_language),
                            onClick = openMenu,
                        )
                    } else {
                        TextButton(onClick = openMenu, modifier = Modifier.heightIn(min = 48.dp)) {
                            Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.settings_item_language))
                        }
                    }
                }
            }

            if (orbit) {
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
                return@Column
            }

            Spacer(Modifier.height(16.dp))

            Box(
                modifier =
                    Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(botAccentColor(null)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Bolt,
                    contentDescription = null,
                    tint = HomeInk,
                    modifier = Modifier.size(44.dp),
                )
            }

            Spacer(Modifier.height(16.dp))

            Text(
                text = stringResource(R.string.landing_title),
                style = LandingTitleStyle,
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

            Spacer(Modifier.height(28.dp))

            Button(
                onClick = onAuthLogin,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) {
                Text(
                    text = stringResource(R.string.landing_action_auth_login),
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            Spacer(Modifier.height(12.dp))

            OutlinedButton(
                onClick = onConnections,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Icon(Icons.Filled.Dns, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.screen_connections))
            }
        }
    }
}
