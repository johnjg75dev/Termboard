package com.alphabitlabs.termboard.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alphabitlabs.termboard.domain.model.KeyboardLayoutType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: SettingsViewModel, onNavigate: (String) -> Unit) {
    val ui by vm.uiState.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(title = {
                Column {
                    Text("Termboard", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "terminal keyboard",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            })
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 32.dp),
        ) {
            SectionCard("Setup") {
                NavRow("Enable / select keyboard", "Turn on Termboard and pick it as the active IME") {
                    onNavigate("setup")
                }
            }

            SectionCard("Layout") {
                Text(
                    "Physical layout",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
                KeyboardLayoutType.entries.chunked(3).forEach { row ->
                    ChoiceRow(
                        options = row.map { it.id.toString() to it.displayName },
                        selectedId = ui.layoutType.id.toString(),
                        onSelect = { vm.setLayout(KeyboardLayoutType.fromId(it.toInt())) },
                    )
                }
                SettingSlider(
                    title = "Keyboard height — portrait",
                    value = ui.sizePortrait.toFloat(),
                    range = 20f..75f,
                    valueLabel = "${ui.sizePortrait}%",
                    onValueChange = { vm.setSizePortrait(it.toInt()) },
                )
                SettingSlider(
                    title = "Keyboard height — landscape",
                    value = ui.sizeLandscape.toFloat(),
                    range = 30f..90f,
                    valueLabel = "${ui.sizeLandscape}%",
                    onValueChange = { vm.setSizeLandscape(it.toInt()) },
                )
                SettingSlider(
                    title = "Font size",
                    value = ui.fontSize,
                    range = 10f..28f,
                    valueLabel = "${ui.fontSize.toInt()} sp",
                    onValueChange = { vm.setFontSize(it) },
                )
            }

            SectionCard("Actions") {
                NavRow("Themes & colors", "9 presets plus custom background/foreground") { onNavigate("themes") }
                NavRow("Symbol rows", "Customize the always-visible symbol strips") { onNavigate("symbols") }
                NavRow("Snippets", "Unlimited pins on the clipboard layer") { onNavigate("snippets") }
            }

            SectionCard("Behaviour") {
                SettingSwitch(
                    "Replace arrows with cut/copy/paste",
                    "Top row shows clipboard actions instead of cursor keys",
                    ui.topRowActions, vm::setTopRowActions,
                )
                SettingSwitch(
                    "Auto-pair brackets and quotes",
                    "Typing ( inserts () and places the cursor inside",
                    ui.autoPairBrackets, vm::setAutoPairBrackets,
                )
                SettingSwitch(
                    "One-handed mode",
                    "Bias the keyboard to one side for thumb typing",
                    ui.oneHanded, vm::setOneHanded,
                )
                SettingSwitch(
                    "Floating keyboard",
                    "Undocked, draggable keyboard window",
                    ui.floating, vm::setFloating,
                )
            }

            SectionCard("Feedback") {
                SettingSwitch("Sound on keypress", checked = ui.sound, onChange = vm::setSound)
                SettingSwitch("Vibrate on keypress", checked = ui.vibrate, onChange = vm::setVibrate)
                SettingSlider(
                    title = "Vibration length",
                    value = ui.vibrateMs.toFloat(),
                    range = 1f..50f,
                    valueLabel = "${ui.vibrateMs} ms",
                    onValueChange = { vm.setVibrateMs(it.toInt()) },
                )
                SettingSwitch(
                    "Key borders",
                    "Draw a subtle outline around every key",
                    ui.borders, vm::setBorders,
                )
            }

            SectionCard("Power user") {
                SettingSwitch(
                    "Ongoing notification",
                    "Keep a notification that force-opens the keyboard",
                    ui.notification, vm::setNotification,
                )
            }

            SectionCard(null) {
                NavRow("About Termboard", "Open source, no tracking", trailingIcon = true) { onNavigate("about") }
            }
        }
    }
}

@Composable
private fun NavRow(
    title: String,
    summary: String,
    trailingIcon: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            )
        }
        Icon(
            imageVector = if (trailingIcon) Icons.Filled.Info else Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}

