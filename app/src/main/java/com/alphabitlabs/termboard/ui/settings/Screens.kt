package com.alphabitlabs.termboard.ui.settings

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alphabitlabs.termboard.BuildConfig
import com.alphabitlabs.termboard.domain.model.KeyboardTheme
import com.alphabitlabs.termboard.domain.model.Snippet


@Composable
fun BackScaffold(
    title: String,
    onBack: () -> Unit,
    content: @Composable (androidx.compose.foundation.layout.PaddingValues) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                      Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding -> content(padding) }
}

/** Opens the standard "enable input method" and "select input method" dialogs. */

@Composable
fun SetupScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var refreshKey by remember { mutableStateOf(0) }
    var testText by remember { mutableStateOf("") }

    val imm = remember(refreshKey) {
        context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
    }
    val enabled = remember(refreshKey) {
        imm?.enabledInputMethodList?.any { it.packageName == context.packageName } == true
    }
    val selected = remember(refreshKey) {
        Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.DEFAULT_INPUT_METHOD,
        )?.startsWith(context.packageName) == true
    }

    BackScaffold("Setup", onBack) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .padding(bottom = 32.dp),
        ) {
            Text(
                "Two steps and Termboard is your keyboard.",
                style = MaterialTheme.typography.titleMedium,
            )
            StepCard(
                number = "1",
                title = "Enable Termboard",
                summary = "Allow the system to use this input method.",
                action = "Open keyboard settings",
            ) {
                context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
            }
            StepCard(
                number = "2",
                title = "Select Termboard",
                summary = "Switch the active keyboard to Termboard.",
                action = "Show keyboard picker",
            ) {
                imm?.showInputMethodPicker()
            }

            StatusLine("Enabled in system settings", enabled)
            StatusLine("Selected as the active keyboard", selected)
            TextButton(onClick = { refreshKey++ }) { Text("Re-check status") }

            Text(
                "Test the keyboard",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 16.dp),
            )
            Text(
                "Tap the field below: Termboard should slide up and every key should " +
                    "type. If nothing appears, check the two steps above — the status " +
                    "lines tell you which one is missing.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            OutlinedTextField(
                value = testText,
                onValueChange = { testText = it },
                label = { Text("Type here") },
                placeholder = { Text("echo \"hello\" | grep h") },
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
                minLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )

            Text(
                "Tip: long-press the space bar any time to switch keyboards. " +
                    "Long-press \u263A to open the clipboard and snippets.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
    }
}

/** Green tick / red cross line used by the setup screen. */
@Composable
private fun StatusLine(label: String, ok: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (ok) "\u2713" else "\u2715",
            color = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(end = 8.dp),
        )
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun StepCard(
    number: String,
    title: String,
    summary: String,
    action: String,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(32.dp).clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center,
        ) {
            Text(number, color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Button(onClick = onClick) { Text(action, fontSize = 11.sp) }
    }
}

@Composable
fun ThemeScreen(vm: SettingsViewModel, onBack: () -> Unit) {
    val ui by vm.uiState.collectAsStateWithLifecycle()
    BackScaffold("Themes", onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()),
        ) {
            KeyboardTheme.presets.forEach { theme ->
                ThemeRow(
                    theme = theme,
                    selected = ui.theme.id == theme.id,
                ) { vm.setThemeId(theme.id) }
            }
            CustomThemeEditor(vm)
            TextButton(
                onClick = { vm.setThemeId("custom") },
                modifier = Modifier.padding(16.dp),
            ) { Text("Use custom colors") }
        }
    }
}

@Composable
private fun ThemeRow(theme: KeyboardTheme, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(
                width = if (selected) 2.dp else 0.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = RoundedCornerShape(12.dp),
            )
            .background(theme.background, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(theme.name, color = theme.foreground, style = MaterialTheme.typography.bodyLarge)
            Text(
                if (theme.isDark) "dark" else "light",
                color = theme.foreground.copy(alpha = 0.6f),
                style = MaterialTheme.typography.labelSmall,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(theme.keyBackground, theme.accent, theme.foreground).forEach { c ->
                Box(Modifier.size(22.dp).clip(RoundedCornerShape(11.dp)).background(c))
            }
        }
    }
}

@Composable
private fun CustomThemeEditor(vm: SettingsViewModel) {
    val presets = listOf(
        0xFF263238L to 0xFFFFFFFFL,
        0xFF000000L to 0xFF00FF7FL,
        0xFF1E1E1EL to 0xFFD4D4D4L,
        0xFF0D1117L to 0xFF58A6FFL,
    )
    Column(Modifier.padding(16.dp)) {
        Text("Quick custom schemes", style = MaterialTheme.typography.titleSmall)
        presets.forEach { [bg, fg] ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(bg))
                    .clickable {
                        vm.setCustomColors(bg, fg)
                        vm.setThemeId("custom")
                    }
                    .padding(10.dp),
            ) {
                Text("custom", color = Color(fg), fontFamily = FontFamily.Monospace)
            }
        }
    }
}

@Composable
fun SymbolsScreen(vm: SettingsViewModel, onBack: () -> Unit) {
    val ui by vm.uiState.collectAsStateWithLifecycle()
    BackScaffold("Symbol rows", onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
        ) {
            SymbolField("Row 1 — numbers / top strip", ui.symbolsMain, vm::setSymbolsMain)
            SymbolField("Row 2 — optional extra strip", ui.symbolsMain2, vm::setSymbolsMain2)
            SymbolField("Bottom row — around the space bar", ui.symbolsMainBottom, vm::setSymbolsMainBottom)
            SymbolField("Symbol layer — row 1", ui.symbolsSym, vm::setSymbolsSym)
            SymbolField("Symbol layer — row 2", ui.symbolsSym2, vm::setSymbolsSym2)
            SymbolField("Symbol layer — row 3 (replaces F-keys)", ui.symbolsSym3, vm::setSymbolsSym3)
            SymbolField("Symbol layer — row 4", ui.symbolsSym4, vm::setSymbolsSym4)
            Text(
                "Characters are laid out in the given order. Empty rows are hidden.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

@Composable
private fun SymbolField(title: String, value: String, onChange: (String) -> Unit) {
    var text by remember(value) { mutableStateOf(value) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(title, style = MaterialTheme.typography.bodyMedium)
        OutlinedTextField(
            value = text,
            onValueChange = { text = it; onChange(it) },
            textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        if (text.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                text.take(20).forEach { SymbolKeyChip(it) }
                if (text.length > 20) Text("…", fontFamily = FontFamily.Monospace)
            }
        }
    }
}

@Composable
fun SnippetsScreen(vm: SettingsViewModel, onBack: () -> Unit) {
    val ui by vm.uiState.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Snippet?>(null) }
    var adding by remember { mutableStateOf(value = false) }
    BackScaffold("Snippets", onBack) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            LazyColumn(Modifier.fillMaxSize()) {
                items(ui.snippets, key = { it.id }) { snippet ->
                    SnippetRow(
                        snippet = snippet,
                        onEdit = { editing = snippet },
                        onDelete = { vm.deleteSnippet(snippet) },
                    )
                }
            }
            Button(
                onClick = { adding = true },
                modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Text("  Add")
            }
        }
    }
    if (adding) {
        SnippetDialog(initial = null, onDismiss = { adding = false }) { title, body ->
            vm.addSnippet(title, body); adding = false
        }
    }
    editing?.let { snippet ->
        SnippetDialog(initial = snippet, onDismiss = { editing = null }) { title, body ->
            vm.updateSnippet(snippet.copy(title = title, body = body)); editing = null
        }
    }
}

@Composable
private fun SnippetRow(snippet: Snippet, onEdit: () -> Unit, onDelete: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onEdit)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(snippet.title, style = MaterialTheme.typography.bodyLarge)
            Text(
                snippet.body.replace("\n", "⏎"),
                maxLines = 2,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Filled.Delete, contentDescription = "Delete snippet")
        }
    }
}

@Composable
private fun SnippetDialog(
    initial: Snippet?,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit,
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var body by remember { mutableStateOf(initial?.body ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New snippet" else "Edit snippet") },
        text = {
            Column {
                OutlinedTextField(
                    value = title, onValueChange = { title = it },
                    label = { Text("Name") }, singleLine = true,
                )
                OutlinedTextField(
                    value = body, onValueChange = { body = it },
                    label = { Text("Text to insert") },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    minLines = 3,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (body.isNotBlank()) onConfirm(title.ifBlank { body.take(12) }, body) },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun AboutScreen(onBack: () -> Unit) {
    BackScaffold("About", onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Termboard", style = MaterialTheme.typography.headlineMedium)
            Text(
                "v${BuildConfig.VERSION_NAME} — Kotlin · Compose · Material 3",
                style = MaterialTheme.typography.labelMedium,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.primary,
            )
            Box(Modifier.height(24.dp))
            Text(
                "A terminal-first keyboard: always-visible symbols, Tab/Esc/F-keys, " +
                    "arrows and cut/copy/paste reachable without switching layers.\n\n" +
                    "Everything stays on your device. No analytics, no network access.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
