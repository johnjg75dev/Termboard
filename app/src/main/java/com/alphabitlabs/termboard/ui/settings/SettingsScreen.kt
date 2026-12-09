package com.alphabitlabs.termboard.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alphabitlabs.termboard.domain.model.KeyboardFont
import com.alphabitlabs.termboard.ime.TermboardNotification
import com.alphabitlabs.termboard.domain.model.KeyboardLayoutType

@Composable
fun SettingsScreen(vm: SettingsViewModel, onNavigate: (String) -> Unit) {
    val ui by vm.uiState.collectAsStateWithLifecycle()
    val studio by vm.studioState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // The toggle notification is useless without POST_NOTIFICATIONS on API 33+,
    // so ask for it the first time the switch is turned on instead of silently
    // failing to show anything.
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            vm.setNotification(true)
            TermboardNotification.show(context)
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Termboard", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "terminal keyboard",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                },
            )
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
                    ) { vm.setLayout(KeyboardLayoutType.fromId(it.toInt())) }
                }
                SettingSlider(
                    title = "Keyboard height — portrait",
                    value = ui.sizePortrait.toFloat(),
                    range = 20f..75f,
                    valueLabel = "${ui.sizePortrait}%",
                ) { vm.setSizePortrait(it.toInt()) }
                SettingSlider(
                    title = "Keyboard height — landscape",
                    value = ui.sizeLandscape.toFloat(),
                    range = 30f..90f,
                    valueLabel = "${ui.sizeLandscape}%",
                ) { vm.setSizeLandscape(it.toInt()) }
                SettingSlider(
                    title = "Font size",
                    value = ui.fontSize,
                    range = 10f..28f,
                    valueLabel = "${ui.fontSize.toInt()} sp",
                ) { vm.setFontSize(it) }
                SettingSlider(
                    title = "Keyboard opacity",
                    value = studio.opacity,
                    range = 0.2f..1f,
                    valueLabel = "${(studio.opacity * 100).toInt()}%",
                ) { vm.setOpacity(it) }
                Text(
                    "Font",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
                KeyboardFont.entries.chunked(3).forEach { row ->
                    ChoiceRow(
                        options = row.map { it.id to it.label },
                        selectedId = studio.font.id,
                    ) { vm.setFont(KeyboardFont.fromId(it)) }
                }
                NavRow(
                    "Custom layouts",
                    "Whole-keyboard layouts with your own buttons, macros and trackpad",
                ) { onNavigate("layouts") }
            }

            SectionCard("Actions") {
                NavRow("Themes & colors", "9 presets plus custom background/foreground") { onNavigate("themes") }
                NavRow("Symbol rows", "Customize the always-visible symbol strips") { onNavigate("symbols") }
                NavRow("Snippets", "Unlimited pins on the clipboard layer") { onNavigate("snippets") }
                NavRow("Macro studio", "Record taps and cursor movements, then bind them to a key") {
                    onNavigate("macros")
                }
                NavRow("Type pad", "Type and copy text when the app has no text field") {
                    onNavigate("typepad")
                }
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
            }

            SectionCard("Feedback") {
                SettingSwitch("Sound on keypress", checked = ui.sound, onChange = vm::setSound)
                SettingSwitch("Vibrate on keypress", checked = ui.vibrate, onChange = vm::setVibrate)
                SettingSlider(
                    title = "Vibration length",
                    value = ui.vibrateMs.toFloat(),
                    range = 1f..50f,
                    valueLabel = "${ui.vibrateMs} ms",
                ) { vm.setVibrateMs(it.toInt()) }
                SettingSwitch(
                    "Key borders",
                    "Draw a subtle outline around every key",
                    ui.borders, vm::setBorders,
                )
            }

            SectionCard("Assistant") {
                NavRow(
                    "AI in the keyboard",
                    "Chat with a local or remote model; optional screen tools for taps, swipes and typing",
                ) { onNavigate("agent") }
            }

            SectionCard("Power user") {
                SettingSwitch(
                    "Keyboard toggle notification",
                    "Permanent notification that shows or hides the keyboard, even when no field has focus",
                    ui.notification,
                ) { enabled ->
                    val needsPermission = enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS,
                        ) != PackageManager.PERMISSION_GRANTED
                    if (needsPermission) {
                        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        vm.setNotification(enabled)
                        // Make the switch take effect immediately, even when the
                        // IME service has not been started yet.
                        if (enabled) TermboardNotification.show(context) else TermboardNotification.hide(context)
                    }
                }
            }

            SectionCard(null) {
                NavRow("About Termboard", "Open source, no tracking", trailingIcon = true) { onNavigate("about") }
            }
        }
    }
}

@Composable
fun NavRow(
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

