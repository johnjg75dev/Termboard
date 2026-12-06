package com.alphabitlabs.termboard.agent

import com.alphabitlabs.termboard.data.json.Json

/**
 * One message in the conversation as the model sees it.
 *
 * Kept separate from the UI's [AgentEntry] list: tool traffic needs precise
 * roles (`tool` messages referencing a `tool_call_id`) and images are attached
 * to user messages, which the chat panel does not render directly.
 */
sealed interface WireMessage {
    data class System(val text: String) : WireMessage

    data class User(val text: String, val imagePngBase64: String? = null) : WireMessage

    data class Assistant(
        val text: String,
        val toolCalls: List<ToolCall> = emptyList(),
    ) : WireMessage

    data class Tool(val callId: String, val name: String, val content: String) : WireMessage
}

/** A function call requested by the model. [arguments] is the raw JSON string. */
data class ToolCall(val id: String, val name: String, val arguments: String)

/** A function the model may call, described with a JSON-schema parameter object. */
data class ToolSpec(
    val name: String,
    val description: String,
    val parameters: Json.Obj,
)

/** Result of executing a tool, plus an optional screenshot for vision models. */
data class ToolOutcome(
    val content: String,
    val imagePngBase64: String? = null,
    val ok: Boolean = true,
)

/** Executes tool calls on the device (implemented by the accessibility bridge). */
interface ToolDispatcher {
    fun available(): Boolean

    suspend fun execute(call: ToolCall): ToolOutcome
}

/** Thrown when an endpoint answers with an HTTP error or an unusable payload. */
class LlmException(message: String, val statusCode: Int = 0) : Exception(message)
