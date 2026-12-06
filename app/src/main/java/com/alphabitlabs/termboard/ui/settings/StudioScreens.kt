package com.alphabitlabs.termboard.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alphabitlabs.termboard.domain.model.CustomKey
import com.alphabitlabs.termboard.domain.model.CustomLayout
import com.alphabitlabs.termboard.domain.model.KeyAction
import com.alphabitlabs.termboard.domain.model.KeyActionType
import com.alphabitlabs.termboard.domain.model.KeyDefinition
import com.alphabitlabs.termboard.domain.model.KeyboardUiState
import com.alphabitlabs.termboard.domain.model.Macro
import com.alphabitlabs.termboard.domain.model.MacroRecorder
import com.alphabitlabs.termboard.domain.model.MacroStep
import com.alphabitlabs.termboard.layout.CustomLayoutBuilder
import com.alphabitlabs.termboard.layout.Layouts
import com.alphabitlabs.termboard.ui.keyboard.KeyboardView

/* ------------------------------------------------------------------------- *
 * Type pad
 * ------------------------------------------------------------------------- */

/**
 * A plain text field that always brings the keyboard up.
 *
 * This is what the notification opens when there is no text field to tap (remote
 * support, a host app that only draws its own UI). The user types here, then
 * copies the text into wherever it is actually needed.
 */
@Composable
fun TypePadScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var text by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    BackScaffold("Type pad", onBack) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .padding(bottom = 32.dp),
        ) {
            Text(
                "Type into this pad when the app you are controlling has no text field of its own.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                "Termboard stays up while you type here. Copy the result and paste it into the remote session.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Type pad") },
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .padding(top = 12.dp)
                    .focusRequester(focusRequester),
            )
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Button(
                    onClick = { copyToClipboard(context, text) },
                    enabled = text.isNotEmpty(),
                ) { Text("Copy all") }
                TextButton(onClick = { text = "" }, enabled = text.isNotEmpty()) { Text("Clear") }
                TextButton(
                    onClick = {
                        // Pasting here is how text from the remote session gets in.
                        text += textFromClipboard(context).orEmpty()
                    },
                ) { Text("Paste") }
            }
        }
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    manager.setPrimaryClip(ClipData.newPlainText("Termboard type pad", text))
}

private fun textFromClipboard(context: Context): String? {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
    return manager.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
}

/* ------------------------------------------------------------------------- *
 * Custom layout list
 * ------------------------------------------------------------------------- */

@Composable
fun CustomLayoutsScreen(
    vm: SettingsViewModel,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onMacros: () -> Unit,
) {
    val studio by vm.studioState.collectAsStateWithLifecycle()
    BackScaffold("Custom layouts", onBack) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 32.dp),
        ) {
            Text(
                "A custom layout replaces the letter rows entirely: every button, its width, its " +
                    "caption and what a tap versus a long-press does are yours to choose. " +
                    "Swipe left or right on the keyboard to cycle through the built-in layouts and these.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )

            SectionCard("Layouts") {
                if (studio.layouts.isEmpty()) {
                    Text(
                        "No custom layouts yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
                studio.layouts.forEach { layout ->
                    LayoutRow(
                        layout = layout,
                        active = layout.id == studio.activeLayoutId,
                        onSelect = { vm.setActiveCustomLayout(layout.id) },
                        onEdit = { onEdit(layout.id) },
                        onDelete = { vm.deleteCustomLayout(layout.id) },
                    )
                }
                Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Button(onClick = { vm.createCustomLayout() }) { Text("New layout") }
                }
            }

            SectionCard("Macros & trackpad") {
                NavRow(
                    "Macro studio",
                    "Record taps and cursor movements, then use them on any button",
                ) { onMacros() }
                Text(
                    "Trackpad: in the editor, give a key the Trackpad action. Dragging then sends arrow " +
                        "keys (cursor movement) and tapping sends Enter; the key can be any width.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun LayoutRow(
    layout: CustomLayout,
    active: Boolean,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).clickable(onClick = onSelect)) {
            Text(
                text = layout.name.ifBlank { "Layout" } + if (active) "  ✓" else "",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
            )
            Text(
                "${layout.rows.size} rows · ${layout.keyCount} keys" +
                    if (active) " · in use" else " · tap to use",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(onClick = onEdit) { Text("Edit") }
        IconButton(onClick = onDelete) {
            Icon(Icons.Filled.Delete, contentDescription = "Delete ${layout.name}")
        }
    }
}

/* ------------------------------------------------------------------------- *
 * Custom layout editor
 * ------------------------------------------------------------------------- */

@Composable
fun CustomLayoutEditorScreen(layoutId: String, vm: SettingsViewModel, onBack: () -> Unit) {
    val studio by vm.studioState.collectAsStateWithLifecycle()
    val layout = studio.layouts.firstOrNull { it.id == layoutId }

    if (layout == null) {
        BackScaffold("Layout", onBack) { padding ->
            Text(
                "This layout no longer exists.",
                modifier = Modifier.padding(padding).padding(16.dp),
            )
        }
        return
    }

    var editing by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    BackScaffold(layout.name.ifBlank { "Layout" }, onBack) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 32.dp),
        ) {
            OutlinedTextField(
                value = layout.name,
                onValueChange = { vm.renameCustomLayout(layoutId, it) },
                label = { Text("Layout name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )

            layout.rows.forEachIndexed { rowIndex, row ->
                SectionCard("Row ${rowIndex + 1}") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        row.forEachIndexed { keyIndex, key ->
                            KeyChip(
                                key = key,
                                modifier = Modifier.weight(key.weight),
                                onClick = { editing = rowIndex to keyIndex },
                            )
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = { vm.addKey(layoutId, rowIndex) }) { Text("+ Key") }
                        TextButton(onClick = { vm.removeRow(layoutId, rowIndex) }) { Text("Delete row") }
                    }
                }
            }

            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Button(onClick = { vm.addRow(layoutId) }) { Text("Add row") }
            }

            SectionCard("Use it") {
                Text(
                    if (layout.id == studio.activeLayoutId) {
                        "This layout is the keyboard's letter layer right now. Swipe left or right on the keyboard to leave it."
                    } else {
                        "Activate it to replace the letter rows, or swipe to it from the keyboard."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
                Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Button(onClick = { vm.setActiveCustomLayout(layoutId) }) { Text("Use this layout") }
                }
            }
        }
    }

    val target = editing
    if (target != null) {
        val (rowIndex, keyIndex) = target
        val key = layout.rows.getOrNull(rowIndex)?.getOrNull(keyIndex)
        if (key != null) {
            KeyEditorDialog(
                key = key,
                macros = studio.macros,
                onDismiss = { editing = null },
                onSave = { updated ->
                    vm.updateKey(layoutId, rowIndex, keyIndex, updated)
                    editing = null
                },
            )
        }
    }
}

@Composable
private fun KeyChip(key: CustomKey, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val isTrackpad = key.action.type == KeyActionType.TOUCHPAD
    Box(
        modifier = modifier
            .height(52.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (isTrackpad) "TRACKPAD" else key.caption(),
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = if (isTrackpad) FontFamily.Default else FontFamily.Monospace,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}

/**
 * Editor for one key: caption, width, tap action and long-press action.
 * Both actions use the same picker, which is how a single key can type text,
 * move the cursor, run a macro or switch layout.
 */
@Composable
private fun KeyEditorDialog(
    key: CustomKey,
    macros: List<Macro>,
    onDismiss: () -> Unit,
    onSave: (CustomKey) -> Unit,
) {
    var label by remember { mutableStateOf(key.label) }
    var weight by remember { mutableStateOf(key.weight) }
    var type by remember { mutableStateOf(key.action.type) }
    var value by remember { mutableStateOf(key.action.value) }
    var longType by remember { mutableStateOf(key.longPressAction.type) }
    var longValue by remember { mutableStateOf(key.longPressAction.value) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit key") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it.take(12) },
                    label = { Text("Caption") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "Width ${"%.1f".format(weight)}×",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 12.dp),
                )
                Slider(
                    value = weight,
                    onValueChange = { weight = it },
                    valueRange = CustomLayout.MIN_WEIGHT..CustomLayout.MAX_WEIGHT,
                )
                ActionEditor(
                    title = "Tap action",
                    type = type,
                    value = value,
                    macros = macros,
                    onTypeChange = { newType ->
                        type = newType
                        value = defaultValueFor(newType, macros)
                    },
                    onValueChange = { value = it },
                )
                ActionEditor(
                    title = "Long-press action",
                    type = longType,
                    value = longValue,
                    macros = macros,
                    onTypeChange = { newType ->
                        longType = newType
                        longValue = defaultValueFor(newType, macros)
                    },
                    onValueChange = { longValue = it },
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        CustomKey(
                            label = label,
                            weight = weight.coerceIn(CustomLayout.MIN_WEIGHT, CustomLayout.MAX_WEIGHT),
                            action = KeyAction(type, value),
                            longPressAction = KeyAction(longType, longValue),
                        ),
                    )
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun ActionEditor(
    title: String,
    type: KeyActionType,
    value: String,
    macros: List<Macro>,
    onTypeChange: (KeyActionType) -> Unit,
    onValueChange: (String) -> Unit,
) {
    Text(
        title,
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
    )
    KeyActionType.editorOrder.chunked(4).forEach { row ->
        ChoiceRow(
            options = row.map { it.id to it.label },
            selectedId = type.id,
        ) { onTypeChange(KeyActionType.fromId(it)) }
    }
    when (type) {
        KeyActionType.TEXT -> OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text("Text to type") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        )
        KeyActionType.KEY -> {
            CustomLayoutBuilder.specialKeys.chunked(5).forEach { row ->
                ChoiceRow(
                    options = row.map { it.first.toString() to it.second },
                    selectedId = value,
                ) { onValueChange(it) }
            }
        }
        KeyActionType.MODIFIER -> ChoiceRow(
            options = listOf("shift" to "Shift", "ctrl" to "Ctrl"),
            selectedId = value,
        ) { onValueChange(it) }
        KeyActionType.MACRO -> if (macros.isEmpty()) {
            Text(
                "Record a macro first (Macro studio).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        } else {
            macros.chunked(2).forEach { row ->
                ChoiceRow(
                    options = row.map { it.id to it.name },
                    selectedId = value,
                ) { onValueChange(it) }
            }
        }
        else -> Unit
    }
}

private fun defaultValueFor(type: KeyActionType, macros: List<Macro>): String = when (type) {
    KeyActionType.TEXT -> ""
    KeyActionType.KEY -> com.alphabitlabs.termboard.layout.KeyCode.ENTER.toString()
    KeyActionType.MODIFIER -> "ctrl"
    KeyActionType.MACRO -> macros.firstOrNull()?.id.orEmpty()
    else -> ""
}

/* ------------------------------------------------------------------------- *
 * Macro studio
 * ------------------------------------------------------------------------- */

/**
 * Records macros by pressing keys on a preview keyboard.
 *
 * Letters and symbols become text steps; arrows, Tab, Enter, Backspace and the
 * clipboard actions become key steps, so a recorded macro moves the cursor as
 * well as typing. The recording preview never sends anything to the editor — it
 * only feeds the recorder.
 */
@Composable
fun MacroStudioScreen(vm: SettingsViewModel, onBack: () -> Unit) {
    val ui by vm.uiState.collectAsStateWithLifecycle()
    val studio by vm.studioState.collectAsStateWithLifecycle()

    val recorder = remember { MacroRecorder() }
    var steps by remember { mutableStateOf<List<MacroStep>>(emptyList()) }
    var recording by remember { mutableStateOf(false) }
    var naming by remember { mutableStateOf(false) }

    val previewRows = remember(ui.topRowActions, ui.layoutType, ui.symbolsMain, ui.symbolsMain2, ui.symbolsMainBottom) {
        listOf(Layouts.topRow(ui.topRowActions)) +
            Layouts.normalLayout(ui.layoutType, ui.symbolsMain, ui.symbolsMain2, ui.symbolsMainBottom)
    }
    val previewState = KeyboardUiState(
        rows = previewRows,
        theme = ui.theme,
        borders = ui.borders,
        fontSizeSp = ui.fontSize,
        font = studio.font,
    )

    BackScaffold("Macro studio", onBack) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 32.dp),
        ) {
            SectionCard("Record") {
                Text(
                    if (recording) {
                        "Recording — press keys below. Arrows, Tab, Enter and Backspace are recorded as " +
                            "cursor/special keys; everything else as text."
                    } else {
                        "Start recording, tap the keys you want replayed, then save. " +
                            "Bind the macro to any custom key from its editor."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
                KeyboardView(
                    state = previewState,
                    onKey = { key: KeyDefinition ->
                        if (recording) steps = recorder.record(key)
                    },
                    onLongPress = {},
                    onLongPressOption = {},
                    heightOverride = 230.dp,
                )
                Text(
                    "${steps.size} step${if (steps.size == 1) "" else "s"} recorded",
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            if (recording) {
                                recording = false
                                steps = recorder.steps()
                            } else {
                                recorder.reset()
                                steps = emptyList()
                                recording = true
                            }
                        },
                    ) { Text(if (recording) "Stop" else "Start recording") }
                    TextButton(
                        onClick = {
                            recorder.reset()
                            steps = emptyList()
                            recording = false
                        },
                        enabled = steps.isNotEmpty() || recording,
                    ) { Text("Clear") }
                    TextButton(
                        onClick = { naming = true },
                        enabled = steps.isNotEmpty(),
                    ) { Text("Save macro") }
                }
                if (steps.isNotEmpty()) {
                    Text(
                        steps.joinToString(" · ") { step ->
                            when (step.kind) {
                                com.alphabitlabs.termboard.domain.model.MacroStepKind.TEXT ->
                                    step.value.replace("\n", "⏎").take(8)
                                com.alphabitlabs.termboard.domain.model.MacroStepKind.KEY ->
                                    CustomLayoutBuilder.captionFor(step.value.toIntOrNull() ?: 0)
                                com.alphabitlabs.termboard.domain.model.MacroStepKind.PAUSE -> "pause"
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }

            SectionCard("Saved macros") {
                if (studio.macros.isEmpty()) {
                    Text(
                        "No macros yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
                studio.macros.forEach { macro ->
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(macro.name, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                MacroRecorder.describe(macro.steps),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { vm.deleteMacro(macro.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete ${macro.name}")
                        }
                    }
                }
            }
        }
    }

    if (naming) {
        var name by remember { mutableStateOf("Macro ${studio.macros.size + 1}") }
        AlertDialog(
            onDismissRequest = { naming = false },
            title = { Text("Save macro") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.addMacro(name, steps)
                        naming = false
                    },
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { naming = false }) { Text("Cancel") } },
        )
    }
}
