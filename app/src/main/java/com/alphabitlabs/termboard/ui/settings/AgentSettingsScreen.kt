package com.alphabitlabs.termboard.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alphabitlabs.termboard.domain.model.AgentEndpointPreset
import com.alphabitlabs.termboard.ime.AgentTools

/**
 * Configuration for the in-keyboard assistant: where requests go, what the model
 * may do, and the switches that gate tool use.
 *
 * Tools are the part that needs care, so they get an explicit warning, a separate
 * "ask before every action" switch, and a live status line saying whether the
 * accessibility service is actually connected.
 */
@Composable
fun AgentSettingsScreen(vm: SettingsViewModel, onBack: () -> Unit) {
    val agent by vm.agent.collectAsStateWithLifecycle()
    val test by vm.agentTest.collectAsStateWithLifecycle()
    val toolsConnected by AgentTools.connected.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var confirmingTools by remember { mutableStateOf(false) }
    var confirmingAutoApprove by remember { mutableStateOf(false) }

    BackScaffold("AI assistant", onBack) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 32.dp),
        ) {
            SectionCard("Assistant") {
                SettingSwitch(
                    title = "Enable the AI panel",
                    summary = "Adds an AI key to the keyboard's top row. The panel shares the keyboard " +
                        "area: beside it in landscape, above it in portrait. Nothing is sent until an " +
                        "endpoint is configured.",
                    checked = agent.enabled,
                    onChange = vm::setAgentEnabled,
                )
                if (!agent.configured && agent.enabled) {
                    Text(
                        "No endpoint yet — choose a preset below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                }
            }

            SectionCard("Endpoint") {
                AgentEndpointPreset.entries.chunked(3).forEach { row ->
                    ChoiceRow(
                        options = row.map { it.id to it.label },
                        selectedId = agent.presetId,
                    ) { id ->
                        val preset = AgentEndpointPreset.fromId(id)
                        vm.applyAgentPreset(preset)
                    }
                }
                Text(
                    if (agent.isLocal) {
                        "Local endpoint: prompts and screen contents stay on this device or your LAN."
                    } else {
                        "Remote endpoint: prompts, and any screenshot you send, leave the device."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (agent.isLocal) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
                AgentField(
                    label = "Base URL",
                    value = agent.baseUrl,
                    placeholder = "http://127.0.0.1:11434/v1",
                    onChange = vm::setAgentBaseUrl,
                )
                AgentField(
                    label = "Model",
                    value = agent.model,
                    placeholder = "llama3.1",
                    onChange = vm::setAgentModel,
                )
                AgentField(
                    label = "API key",
                    value = agent.apiKey,
                    placeholder = "not needed for local servers",
                    onChange = vm::setAgentApiKey,
                    secret = true,
                )
                Text(
                    "Any OpenAI-compatible /chat/completions endpoint works, with or without streaming " +
                        "keys. Cleartext HTTP is allowed so local servers on your LAN work.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { vm.testAgentConnection() },
                        enabled = agent.configured && test !is AgentTestState.Testing,
                    ) { Text(if (test is AgentTestState.Testing) "Testing…" else "Test connection") }
                }
                when (val result = test) {
                    is AgentTestState.Ok -> StatusNote(
                        "Connected — the endpoint answered.",
                        success = true,
                    )
                    is AgentTestState.Failed -> StatusNote(result.message, success = false)
                    else -> Unit
                }
            }

            SectionCard("Generation") {
                SettingSlider(
                    title = "Temperature",
                    value = agent.temperature,
                    range = 0f..2f,
                    valueLabel = String.format("%.1f", agent.temperature),
                ) { vm.setAgentTemperature(it) }
                Text(
                    "System prompt",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
                OutlinedTextField(
                    value = agent.systemPrompt,
                    onValueChange = vm::setAgentSystemPrompt,
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }

            SectionCard("Tools") {
                Text(
                    "Tools let the model read the screen (accessibility tree and, optionally, " +
                        "screenshots) and drive it: taps, swipes, typing, system keys and launching apps. " +
                        "That is powerful, so it is off unless you turn it on, and every action is shown " +
                        "in the chat.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
                SettingSwitch(
                    title = "Allow tools",
                    summary = if (toolsConnected) {
                        "Accessibility service connected."
                    } else {
                        "Accessibility service is off — tools cannot run yet."
                    },
                    checked = agent.toolsEnabled,
                    onChange = { enabled ->
                        if (enabled) confirmingTools = true else vm.setAgentToolsEnabled(false)
                    },
                )
                Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    TextButton(onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }) {
                        Text(if (toolsConnected) "Accessibility settings" else "Enable the service")
                    }
                }
                SettingSwitch(
                    title = "Screenshots (vision models)",
                    summary = "Attach a downscaled screenshot when the model asks for one",
                    checked = agent.visionEnabled,
                    onChange = vm::setAgentVisionEnabled,
                )
                SettingSwitch(
                    title = "Run actions without asking",
                    summary = "Off: every tool call waits for Allow/Decline in the chat panel",
                    checked = agent.autoApprove,
                    onChange = { enabled ->
                        if (enabled) confirmingAutoApprove = true else vm.setAgentAutoApprove(false)
                    },
                )
            }

            SectionCard("Notes") {
                Text(
                    "The assistant lives in the keyboard window. While you type into its composer, " +
                        "Termboard's keys feed the chat instead of the app — nothing leaks to the app " +
                        "until you switch back. Conversation history is kept in memory only.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
            }
        }
    }

    if (confirmingTools) {
        AlertDialog(
            onDismissRequest = { confirmingTools = false },
            title = { Text("Allow the assistant to control the screen?") },
            text = {
                Text(
                    "With tools on, the model can read what is on your screen and tap, swipe or type " +
                        "in any app. Keep \"Run actions without asking\" off to approve each step.\n\n" +
                        "The accessibility service also needs to be enabled in system settings.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.setAgentToolsEnabled(true)
                    confirmingTools = false
                    context.startActivity(
                        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }) { Text("Allow tools") }
            },
            dismissButton = { TextButton(onClick = { confirmingTools = false }) { Text("Cancel") } },
        )
    }

    if (confirmingAutoApprove) {
        AlertDialog(
            onDismissRequest = { confirmingAutoApprove = false },
            title = { Text("Run tool actions without asking?") },
            text = {
                Text(
                    "Every tap, swipe and keystroke the model requests will execute immediately. " +
                        "You can press Stop in the panel at any time, but the action may already have " +
                        "happened.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.setAgentAutoApprove(true)
                    confirmingAutoApprove = false
                }) { Text("Run automatically") }
            },
            dismissButton = { TextButton(onClick = { confirmingAutoApprove = false }) { Text("Keep asking") } },
        )
    }
}

@Composable
private fun AgentField(
    label: String,
    value: String,
    placeholder: String,
    onChange: (String) -> Unit,
    secret: Boolean = false,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        placeholder = { Text(placeholder, fontFamily = FontFamily.Monospace) },
        singleLine = true,
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

@Composable
private fun StatusNote(text: String, success: Boolean) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (success) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                else MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = if (success) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
        )
    }
}
