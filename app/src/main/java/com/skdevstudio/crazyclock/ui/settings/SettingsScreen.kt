package com.skdevstudio.crazyclock.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.skdevstudio.crazyclock.data.SettingsRepository
import com.skdevstudio.crazyclock.data.ThemeMode
import com.skdevstudio.crazyclock.ui.components.BrandCard
import com.skdevstudio.crazyclock.ui.components.IconTile
import com.skdevstudio.crazyclock.ui.components.ScreenScaffold
import com.skdevstudio.crazyclock.ui.components.SectionLabel
import com.skdevstudio.crazyclock.ui.components.SelectDot
import com.skdevstudio.crazyclock.ui.components.TopBar
import com.skdevstudio.crazyclock.ui.theme.Brand
import com.skdevstudio.crazyclock.ui.theme.Space
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repository = remember { SettingsRepository(context) }
    val mode by repository.themeMode.collectAsState(initial = ThemeMode.DARK)
    val scope = rememberCoroutineScope()

    ScreenScaffold(
        header = {
            TopBar(
                "Settings",
                leading = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Brand.Text) }
                },
            )
        },
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Space.page, vertical = Space.m),
            verticalArrangement = Arrangement.spacedBy(Space.m),
        ) {
            SectionLabel("Appearance")
            ThemeMode.entries.forEach { option ->
                val (icon, hint) = when (option) {
                    ThemeMode.AUTO -> Icons.Rounded.BrightnessAuto to "Match your phone's setting"
                    ThemeMode.LIGHT -> Icons.Rounded.LightMode to "White screens, black buttons"
                    ThemeMode.DARK -> Icons.Rounded.DarkMode to "Black screens, easy on the eyes at night"
                }
                BrandCard(
                    Modifier.fillMaxWidth(),
                    selected = option == mode,
                    onClick = { scope.launch { repository.setThemeMode(option) } },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconTile(icon, highlighted = option == mode, size = 40.dp)
                        Column(Modifier.weight(1f).padding(horizontal = Space.l)) {
                            Text(option.title, style = MaterialTheme.typography.titleMedium, color = Brand.Text)
                            Spacer(Modifier.height(Space.xs / 2))
                            Text(hint, style = MaterialTheme.typography.bodyMedium, color = Brand.TextMuted)
                        }
                        SelectDot(option == mode)
                    }
                }
            }
        }
    }
}

