package com.alphabitlabs.termboard.agent

import com.alphabitlabs.termboard.domain.model.AgentSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Everything one agent run needs, read fresh at the start of every request. */
data class AgentConfig(
    val baseUrl: String,
    val apiKey: String,
    val model: String,
    val temperature: Double,
    val systemPrompt: String,
    val toolsEnabled: Boolean,
    val autoApprove: Boolean,
    val visionEnabled: Boolean = false,
    val maxSteps: Int = AgentSettings.MAX_TOOL_STEPS,
    val maxHistory: Int = 40,
) {
    val configured: Boolean get() = baseUrl.isNotBlank() && model.isNotBlank()

    companion object {
        fun from(settings: AgentSettings) = AgentConfig(
            baseUrl = settings.baseUrl,
            apiKey = settings.apiKey,
            model = settings.model,
            temperature = settings.temperature.toDouble(),
            systemPrompt = settings.systemPrompt,
            toolsEnabled = settings.toolsEnabled,
            autoApprove = settings.autoApprove,
            visionEnabled = settings.visionEnabled,
        )
    }
}

/** One row in the chat transcript. */
sealed interface AgentEntry {
    data class User(val text: String) : AgentEntry

    data class Assistant(val text: String) : AgentEntry

    /** A tool call, shown as a small chip so every action is visible. */
    data class Tool(val name: String, val summary: String, val ok: Boolean) : AgentEntry

    data class Note(val text: String) : AgentEntry
}

data class AgentState(
    val entries: List<AgentEntry> = emptyList(),
    /** Text of the reply currently streaming in, emptied when it lands. */
    val streaming: String = "",
    val busy: Boolean = false,
    val error: String? = null,
    val pendingApproval: ToolCall? = null,
) {
    val empty: Boolean get() = entries.isEmpty() && streaming.isEmpty() && !busy
}

/**
 * The chat + tool loop.
 *
 * Deliberately free of Android types: the transport and the tool dispatcher are
 * injected, so the whole loop (streaming, tool execution, approval, denial,
 * step caps, history trimming, cancellation) is unit-tested with fakes.
 */
class AgentEngine(
    private val scope: CoroutineScope,
    private val transport: LlmTransport,
    private val tools: ToolDispatcher,
    private val config: () -> AgentConfig,
) {

    private val _state = MutableStateFlow(AgentState())
    val state: StateFlow<AgentState> = _state.asStateFlow()

    private val history = mutableListOf<WireMessage>()
    private var job: Job? = null
    private var approvalGate: CompletableDeferred<Boolean>? = null

    /** True while a reply is streaming or a tool is running. */
    val isBusy: Boolean get() = job?.isActive == true

    fun send(rawPrompt: String) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty()) return
        if (_state.value.busy) return
        history += WireMessage.User(prompt)
        _state.value = _state.value.copy(
            entries = _state.value.entries + AgentEntry.User(prompt),
            busy = true,
            error = null,
        )
        job?.cancel()
        job = scope.launch { runLoop() }
    }

    private suspend fun runLoop() {
        var steps = 0
        var hitStepCap = false
        try {
            while (steps < config().maxSteps) {
                steps++
                val reply = streamReply()
                // A reply that only carries tool calls still belongs in the context:
                // the tool results that follow are only valid after it.
                if (reply.text.isNotEmpty() || reply.toolCalls.isNotEmpty()) history += reply
                if (reply.text.isNotEmpty()) addEntry(AgentEntry.Assistant(reply.text))
                if (reply.toolCalls.isEmpty()) break

                val cfg = config()
                if (!cfg.toolsEnabled || !tools.available()) {
                    val reason = if (!cfg.toolsEnabled) {
                        "Tools are turned off, so I can't act on the device."
                    } else {
                        "The accessibility service is not running, so I can't act on the device."
                    }
                    addEntry(AgentEntry.Note(reason))
                    history += WireMessage.Assistant(reason)
                    break
                }

                for (call in reply.toolCalls) {
                    executeTool(call, cfg)
                }
                // The model wanted to keep going but this was the last allowed step.
                if (steps >= config().maxSteps) hitStepCap = true
            }
            if (hitStepCap) {
                addEntry(AgentEntry.Note("Stopped after ${config().maxSteps} steps. Ask again to continue."))
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: LlmException) {
            _state.value = _state.value.copy(error = error.message ?: "Request failed")
        } catch (error: Exception) {
            _state.value = _state.value.copy(error = error.message ?: "Request failed")
        } finally {
            approvalGate = null
            _state.value = _state.value.copy(busy = false, streaming = "", pendingApproval = null)
        }
    }

    private suspend fun streamReply(): WireMessage.Assistant {
        val cfg = config()
        if (!cfg.configured) throw LlmException("Set an endpoint and model first")
        val request = LlmRequest(
            baseUrl = cfg.baseUrl,
            apiKey = cfg.apiKey,
            model = cfg.model,
            temperature = cfg.temperature,
            messages = buildMessages(cfg),
            tools = if (cfg.toolsEnabled && tools.available()) ToolSpecs.forConfig(cfg.visionEnabled) else emptyList(),
        )
        var completed: WireMessage.Assistant? = null
        transport.stream(request).collect { event ->
            when (event) {
                is LlmEvent.Text -> _state.value = _state.value.copy(
                    streaming = _state.value.streaming + event.delta,
                )
                is LlmEvent.Completed -> completed = event.reply
            }
        }
        _state.value = _state.value.copy(streaming = "")
        return completed ?: throw LlmException("The endpoint closed the stream without a reply")
    }

    private suspend fun executeTool(call: ToolCall, cfg: AgentConfig) {
        if (!cfg.autoApprove) {
            val gate = CompletableDeferred<Boolean>()
            approvalGate = gate
            _state.value = _state.value.copy(pendingApproval = call)
            val granted = gate.await()
            approvalGate = null
            _state.value = _state.value.copy(pendingApproval = null)
            if (!granted) {
                val denial = "The user declined this action."
                history += WireMessage.Tool(call.id, call.name, denial)
                addEntry(AgentEntry.Tool(call.name, "declined", false))
                return
            }
        }

        val outcome = try {
            tools.execute(call)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            ToolOutcome("Tool failed: ${error.message}", ok = false)
        }
        history += WireMessage.Tool(call.id, call.name, outcome.content)
        addEntry(AgentEntry.Tool(call.name, summarise(call, outcome), outcome.ok))
        if (outcome.imagePngBase64 != null) {
            // Vision models get the pixels; text-only models just see the note.
            if (cfg.visionEnabled) {
                history += WireMessage.User("Screenshot after ${call.name}.", outcome.imagePngBase64)
            }
        }
    }

    /** Approves the pending tool call. */
    fun approve() {
        approvalGate?.complete(true)
    }

    /** Refuses the pending tool call; the model is told it was declined. */
    fun deny() {
        approvalGate?.complete(false)
    }

    /** Cancels the in-flight request or tool run. */
    fun stop() {
        approvalGate?.complete(false)
        approvalGate = null
        job?.cancel()
        job = null
        _state.value = _state.value.copy(busy = false, streaming = "", pendingApproval = null)
    }

    /** Clears the transcript and the context sent to the model. */
    fun clear() {
        stop()
        history.clear()
        _state.value = AgentState()
    }

    private fun buildMessages(cfg: AgentConfig): List<WireMessage> {
        val messages = mutableListOf<WireMessage>()
        if (cfg.systemPrompt.isNotBlank()) messages += WireMessage.System(cfg.systemPrompt)
        messages += trimmedHistory(cfg.maxHistory)
        return messages
    }

    /**
     * Keeps the newest [max] messages, cutting at a user message so a `tool`
     * result is never sent without the assistant call that produced it (servers
     * reject orphaned tool messages).
     */
    private fun trimmedHistory(max: Int): List<WireMessage> {
        if (history.size <= max) return history.toList()
        var cut = history.size - max
        while (cut < history.size && history[cut] !is WireMessage.User) cut++
        if (cut >= history.size) {
            // No user turn in the window: start at the first message that does not
            // depend on an earlier one, so a tool result is never sent alone.
            cut = history.size - max
            while (cut < history.size && dependsOnEarlier(history[cut])) cut++
        }
        return if (cut >= history.size) emptyList() else history.subList(cut, history.size).toList()
    }

    private fun dependsOnEarlier(message: WireMessage): Boolean = when (message) {
        is WireMessage.Tool -> true
        is WireMessage.Assistant -> message.toolCalls.isNotEmpty()
        else -> false
    }

    private fun addEntry(entry: AgentEntry) {
        _state.value = _state.value.copy(entries = _state.value.entries + entry)
    }

    private fun summarise(call: ToolCall, outcome: ToolOutcome): String {
        val first = outcome.content.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty()
        return first.take(80).ifEmpty { call.name }
    }

    /** Number of messages currently held in context (for diagnostics/tests). */
    val historySize: Int get() = history.size

    /** The untrimmed context, for tests that check message ordering. */
    internal fun historySnapshot(): List<WireMessage> = history.toList()
}
