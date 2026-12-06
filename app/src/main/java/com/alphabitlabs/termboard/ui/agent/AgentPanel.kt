package com.alphabitlabs.termboard.ui.agent

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alphabitlabs.termboard.agent.AgentEntry
import com.alphabitlabs.termboard.agent.AgentState
import com.alphabitlabs.termboard.domain.model.AgentSettings
import com.alphabitlabs.termboard.domain.model.KeyboardTheme

/**
 * The chat panel that shares the IME window with the keyboard.
 *
 * It is intentionally dense (12 sp body, 4 dp gaps): the whole point is that it
 * lives in the space where a normal keyboard's top row would be, or in the right
 * half of a landscape keyboard.
 */
@Composable
fun AgentPanel(
    chat: AgentState,
    draft: String,
    inputActive: Boolean,
    settings: AgentSettings,
    toolsConnected: Boolean,
    theme: KeyboardTheme,
    fontFamily: FontFamily,
    modifier: Modifier = Modifier,
    onStartInput: () -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onApprove: () -> Unit,
    onDeny: () -> Unit,
    onClear: () -> Unit,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit,
) {
    val panel = theme.background.copy(alpha = 1f)
    val ink = theme.foreground
    val subtle = theme.foreground.copy(alpha = 0.6f)
    val accent = theme.accent

    // Keep the newest line visible while a reply streams in.
    val listState = rememberLazyListState()
    LaunchedEffect(chat.entries.size, chat.streaming.isNotEmpty(), chat.busy) {
        if (chat.entries.isEmpty()) return@LaunchedEffect
        val trailing = if (chat.streaming.isNotEmpty() || chat.busy) 1 else 0
        listState.animateScrollToItem(chat.entries.size - 1 + trailing)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(panel)
            .padding(horizontal = 6.dp, vertical = 4.dp),
    ) {
        AgentHeader(
            settings = settings,
            toolsConnected = toolsConnected,
            theme = theme,
            fontFamily = fontFamily,
            onClear = onClear,
            onOpenSettings = onOpenSettings,
            onClose = onClose,
        )

        if (!settings.configured) {
            Column(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    "Connect a model to chat from the keyboard",
                    color = ink,
                    fontSize = 13.sp,
                    fontFamily = fontFamily,
                    textAlign = TextAlign.Center,
                )
                Text(
                    "Local servers (Ollama, LM Studio, llama.cpp) or any OpenAI-compatible " +
                        "endpoint. Nothing is sent until you configure one.",
                    color = subtle,
                    fontSize = 11.sp,
                    fontFamily = fontFamily,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 4.dp, start = 12.dp, end = 12.dp),
                )
                PanelButton("Set up endpoint", accent, fontFamily, onOpenSettings, Modifier.padding(top = 8.dp))
            }
            return@Column
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth().weight(1f).padding(top = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (chat.entries.isEmpty() && chat.streaming.isEmpty() && !chat.busy) {
                item {
                    Text(
                        text = "Ask anything. Type with this keyboard; the app behind keeps its focus " +
                            "unless you turn on tools.",
                        color = subtle,
                        fontSize = 11.sp,
                        fontFamily = fontFamily,
                        modifier = Modifier.padding(4.dp),
                    )
                }
            }
            itemsIndexed(chat.entries) { _, entry -> AgentRow(entry, theme, fontFamily) }
            if (chat.streaming.isNotEmpty()) {
                item { AgentRow(AgentEntry.Assistant(chat.streaming), theme, fontFamily, streaming = true) }
            }
            if (chat.busy && chat.streaming.isEmpty()) {
                item {
                    Text(
                        "…thinking",
                        color = subtle,
                        fontSize = 11.sp,
                        fontFamily = fontFamily,
                        modifier = Modifier.padding(4.dp),
                    )
                }
            }
        }

        chat.pendingApproval?.let { call ->
            ApprovalCard(
                description = describeCall(call.name, call.arguments),
                theme = theme,
                fontFamily = fontFamily,
                onApprove = onApprove,
                onDeny = onDeny,
            )
        }

        chat.error?.let { message ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF7F1D1D))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    message,
                    color = Color.White,
                    fontSize = 11.sp,
                    fontFamily = fontFamily,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onOpenSettings) {
                    Text("Settings", fontSize = 11.sp, color = Color.White)
                }
            }
        }

        Composer(
            draft = draft,
            inputActive = inputActive,
            busy = chat.busy,
            theme = theme,
            fontFamily = fontFamily,
            onStartInput = onStartInput,
            onSend = onSend,
            onStop = onStop,
        )
    }
}

@Composable
private fun AgentHeader(
    settings: AgentSettings,
    toolsConnected: Boolean,
    theme: KeyboardTheme,
    fontFamily: FontFamily,
    onClear: () -> Unit,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit,
) {
    val subtitle = buildString {
        append(settings.model.ifBlank { "no model" })
        if (settings.toolsEnabled) {
            append(" · tools ")
            append(if (toolsConnected) "on" else "off")
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(
                    when {
                        !settings.configured -> Color(0xFF9CA3AF)
                        settings.isLocal -> Color(0xFF34D399)
                        else -> Color(0xFF60A5FA)
                    },
                ),
        )
        Column(Modifier.weight(1f).padding(start = 6.dp)) {
            Text(
                "AI",
                color = theme.foreground,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = fontFamily,
            )
            Text(
                subtitle,
                color = theme.foreground.copy(alpha = 0.55f),
                fontSize = 9.sp,
                fontFamily = fontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        HeaderAction("clear", theme, fontFamily, onClear)
        HeaderAction("⚙", theme, fontFamily, onOpenSettings)
        HeaderAction("✕", theme, fontFamily, onClose)
    }
}

@Composable
private fun HeaderAction(
    label: String,
    theme: KeyboardTheme,
    fontFamily: FontFamily,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Text(
            label,
            color = theme.foreground.copy(alpha = 0.7f),
            fontSize = 11.sp,
            fontFamily = fontFamily,
        )
    }
}

@Composable
private fun AgentRow(
    entry: AgentEntry,
    theme: KeyboardTheme,
    fontFamily: FontFamily,
    streaming: Boolean = false,
) {
    when (entry) {
        is AgentEntry.User -> Text(
            text = entry.text,
            color = theme.accent,
            fontSize = 12.sp,
            fontFamily = fontFamily,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
        )
        is AgentEntry.Assistant -> Text(
            text = entry.text.ifEmpty { "…" } + if (streaming) "▌" else "",
            color = theme.foreground,
            fontSize = 12.sp,
            fontFamily = fontFamily,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
        )
        is AgentEntry.Tool -> Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(theme.keyBackground.copy(alpha = 0.6f))
                .padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (entry.ok) "⚙" else "⚠",
                color = if (entry.ok) theme.accent else Color(0xFFF59E0B),
                fontSize = 10.sp,
            )
            Text(
                text = entry.name,
                color = theme.foreground,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(start = 4.dp),
            )
            Text(
                text = entry.summary,
                color = theme.foreground.copy(alpha = 0.55f),
                fontSize = 10.sp,
                fontFamily = fontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 6.dp).weight(1f),
            )
        }
        is AgentEntry.Note -> Text(
            text = entry.text,
            color = theme.foreground.copy(alpha = 0.6f),
            fontSize = 10.sp,
            fontFamily = fontFamily,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun ApprovalCard(
    description: String,
    theme: KeyboardTheme,
    fontFamily: FontFamily,
    onApprove: () -> Unit,
    onDeny: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(theme.keyBackground)
            .border(1.dp, theme.accent.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
            .padding(6.dp),
    ) {
        Text(
            "Allow this action?",
            color = theme.foreground,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = fontFamily,
        )
        Text(
            description,
            color = theme.foreground.copy(alpha = 0.75f),
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp),
        )
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PanelButton("Allow", theme.accent, fontFamily, onApprove, Modifier.weight(1f))
            PanelButton("Decline", theme.foreground.copy(alpha = 0.5f), fontFamily, onDeny, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Composer(
    draft: String,
    inputActive: Boolean,
    busy: Boolean,
    theme: KeyboardTheme,
    fontFamily: FontFamily,
    onStartInput: () -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(theme.keyBackground)
                .border(
                    width = if (inputActive) 1.5.dp else 0.dp,
                    color = if (inputActive) theme.accent else Color.Transparent,
                    shape = RoundedCornerShape(8.dp),
                )
                .clickable(onClick = onStartInput)
                .padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            Text(
                text = when {
                    draft.isNotEmpty() -> draft + if (inputActive) "▌" else ""
                    inputActive -> "Type with the keyboard below…"
                    else -> "Tap to type with Termboard's keys"
                },
                color = if (draft.isEmpty()) theme.foreground.copy(alpha = 0.5f) else theme.foreground,
                fontSize = 12.sp,
                fontFamily = fontFamily,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (busy) {
            PanelButton("Stop", theme.accent, fontFamily, onStop, Modifier.padding(start = 6.dp))
        } else {
            val enabled = draft.isNotBlank()
            Box(
                Modifier
                    .padding(start = 6.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (enabled) theme.accent else theme.keyBackground)
                    .clickable(enabled = enabled, onClick = onSend)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Text(
                    "↑",
                    color = if (enabled) Color.Black else theme.foreground.copy(alpha = 0.4f),
                    fontSize = 13.sp,
                    fontFamily = fontFamily,
                )
            }
        }
    }
}

@Composable
private fun PanelButton(
    label: String,
    color: Color,
    fontFamily: FontFamily,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.18f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = color, fontSize = 11.sp, fontFamily = fontFamily)
    }
}

/** Human-readable description of a pending tool call for the approval card. */
fun describeCall(name: String, arguments: String): String = buildString {
    append(name)
    if (arguments.isNotBlank() && arguments != "{}") {
        append(' ')
        append(arguments.take(160))
    }
}
