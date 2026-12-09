package com.alphabitlabs.termboard.agent

import kotlinx.coroutines.flow.Flow

/** Everything needed for one round trip to the model. */
data class LlmRequest(
    val baseUrl: String,
    val apiKey: String,
    val model: String,
    val temperature: Double,
    val messages: List<WireMessage>,
    val tools: List<ToolSpec> = emptyList(),
)

/**
 * Events emitted while streaming a completion.
 *
 * Transports assemble protocol details (fragmented `tool_calls`, `finish_reason`)
 * themselves and only hand the engine text deltas plus the finished message, so
 * the engine stays protocol-agnostic and easy to test.
 */
sealed interface LlmEvent {
    data class Text(val delta: String) : LlmEvent

    data class Completed(val reply: WireMessage.Assistant) : LlmEvent
}

/** Streams one assistant reply. Errors are thrown as [LlmException]. */
fun interface LlmTransport {
    fun stream(request: LlmRequest): Flow<LlmEvent>
}
