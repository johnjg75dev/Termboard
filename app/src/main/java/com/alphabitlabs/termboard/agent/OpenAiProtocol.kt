package com.alphabitlabs.termboard.agent

import com.alphabitlabs.termboard.data.json.Json
import com.alphabitlabs.termboard.data.json.array
import com.alphabitlabs.termboard.data.json.int
import com.alphabitlabs.termboard.data.json.obj
import com.alphabitlabs.termboard.data.json.parseJson
import com.alphabitlabs.termboard.data.json.string
import com.alphabitlabs.termboard.data.json.toJsonString

/**
 * OpenAI-compatible `/chat/completions` wire format: request building, SSE chunk
 * parsing and tool-call reassembly.
 *
 * All of this is pure Kotlin, which is why the whole protocol layer is covered by
 * JVM unit tests instead of needing a model or a device.
 */
object OpenAiProtocol {

    const val DONE_MARKER = "[DONE]"
    private const val SSE_DATA_PREFIX = "data:"

    /** Normalises `http://host:port/v1` (or a full URL) into the completions endpoint. */
    fun endpoint(baseUrl: String): String {
        val trimmed = baseUrl.trim().trimEnd('/')
        if (trimmed.isEmpty()) return ""
        return if (trimmed.endsWith("/chat/completions")) trimmed else "$trimmed/chat/completions"
    }

    /** Builds the JSON body. `stream` is only false for connection tests. */
    fun requestBody(
        request: LlmRequest,
        stream: Boolean = true,
    ): String {
        val messages = Json.Arr(request.messages.map { it.toJson() })
        val body = Json.obj(
            "model" to Json.Str(request.model),
            "messages" to messages,
            "stream" to Json.Bool(stream),
            "temperature" to Json.Num(request.temperature),
            "tools" to if (request.tools.isEmpty()) null else Json.Arr(request.tools.map { it.toJson() }),
            "tool_choice" to if (request.tools.isEmpty()) null else Json.Str("auto"),
        )
        return body.toJsonString()
    }

    private fun WireMessage.toJson(): Json = when (this) {
        is WireMessage.System -> Json.obj(
            "role" to Json.Str("system"),
            "content" to Json.Str(text),
        )
        is WireMessage.User -> if (imagePngBase64 == null) {
            Json.obj("role" to Json.Str("user"), "content" to Json.Str(text))
        } else {
            Json.obj(
                "role" to Json.Str("user"),
                "content" to Json.Arr(
                    listOf(
                        Json.obj("type" to Json.Str("text"), "text" to Json.Str(text)),
                        Json.obj(
                            "type" to Json.Str("image_url"),
                            "image_url" to Json.obj(
                                "url" to Json.Str("data:image/png;base64,$imagePngBase64"),
                            ),
                        ),
                    ),
                ),
            )
        }
        is WireMessage.Assistant -> Json.obj(
            "role" to Json.Str("assistant"),
            "content" to text.ifEmpty { null }?.let { Json.Str(it) },
            "tool_calls" to toolCalls.ifEmpty { null }?.let { calls ->
                Json.Arr(
                    calls.map { call ->
                        Json.obj(
                            "id" to Json.Str(call.id),
                            "type" to Json.Str("function"),
                            "function" to Json.obj(
                                "name" to Json.Str(call.name),
                                "arguments" to Json.Str(call.arguments),
                            ),
                        )
                    },
                )
            },
        )
        is WireMessage.Tool -> Json.obj(
            "role" to Json.Str("tool"),
            "tool_call_id" to Json.Str(callId),
            "content" to Json.Str(content),
        )
    }

    private fun ToolSpec.toJson(): Json = Json.obj(
        "type" to Json.Str("function"),
        "function" to Json.obj(
            "name" to Json.Str(name),
            "description" to Json.Str(description),
            "parameters" to parameters,
        ),
    )

    /** One decoded SSE chunk. Unknown/irrelevant chunks decode to null. */
    sealed interface Chunk {
        data class Text(val delta: String) : Chunk

        data class ToolCallDelta(
            val index: Int,
            val id: String?,
            val name: String?,
            val arguments: String?,
        ) : Chunk

        data class Finished(val reason: String?) : Chunk
    }

    /**
     * Extracts the payload of an SSE line. Returns null for blank lines, comments
     * and non-`data:` fields (event ids, retry hints, keep-alive comments).
     */
    fun dataPayload(line: String): String? {
        val trimmed = line.trim()
        if (!trimmed.startsWith(SSE_DATA_PREFIX)) return null
        return trimmed.removePrefix(SSE_DATA_PREFIX).trim().takeIf { it.isNotEmpty() }
    }

    /**
     * Parses one `data:` payload into chunks. Malformed payloads yield an empty
     * list rather than an exception: a single bad keep-alive must not kill the
     * stream in the middle of an answer.
     */
    fun parseChunks(payload: String): List<Chunk> {
        if (payload == DONE_MARKER) return listOf(Chunk.Finished("stop"))
        val root = try {
            parseJson(payload)
        } catch (_: IllegalArgumentException) {
            return emptyList()
        }
        val choice = root.array("choices").firstOrNull() ?: return emptyList()
        val finish = choice.string("finish_reason")
        val delta = choice.obj("delta") ?: choice.obj("message")
        val text = delta.string("content")
        val calls = delta.array("tool_calls").mapIndexedNotNull { position, call ->
            val fn = call.obj("function")
            val name = fn.string("name")
            val args = fn.string("arguments")
            val id = call.string("id")
            if (name == null && args == null && id == null) {
                null
            } else {
                Chunk.ToolCallDelta(call.int("index") ?: position, id, name, args)
            }
        }
        val chunks = mutableListOf<Chunk>()
        if (!text.isNullOrEmpty()) chunks += Chunk.Text(text)
        chunks += calls
        if (finish != null) chunks += Chunk.Finished(finish)
        return chunks
    }

    /** Convenience for callers that only care about the first chunk of a payload. */
    fun parseChunk(payload: String): Chunk? = parseChunks(payload).firstOrNull()

    /** Assembles fragmented tool calls and text into a final assistant message. */
    class Assembler {
        private val text = StringBuilder()
        private val calls = LinkedHashMap<Int, MutableCall>()

        val textSoFar: String get() = text.toString()

        fun onChunk(chunk: Chunk) {
            when (chunk) {
                is Chunk.Text -> text.append(chunk.delta)
                is Chunk.ToolCallDelta -> {
                    val call = calls.getOrPut(chunk.index) { MutableCall() }
                    chunk.id?.let { call.id.append(it) }
                    chunk.name?.let { call.name.append(it) }
                    chunk.arguments?.let { call.arguments.append(it) }
                }
                is Chunk.Finished -> Unit
            }
        }

        fun build(): WireMessage.Assistant = WireMessage.Assistant(
            text = text.toString(),
            toolCalls = calls.entries.sortedBy { it.key }.mapNotNull { (index, call) ->
                val name = call.name.toString()
                if (name.isEmpty()) return@mapNotNull null
                ToolCall(
                    id = call.id.toString().ifEmpty { "call_$index" },
                    name = name,
                    arguments = call.arguments.toString().ifEmpty { "{}" },
                )
            },
        )

        private class MutableCall {
            val id = StringBuilder()
            val name = StringBuilder()
            val arguments = StringBuilder()
        }
    }

    /** Best-effort error text from a non-2xx response body. */
    fun errorMessage(statusCode: Int, body: String): String {
        val parsed = try {
            parseJson(body)
        } catch (_: IllegalArgumentException) {
            null
        }
        val detail = parsed?.obj("error")?.string("message")
            ?: parsed?.string("message")
            ?: body.take(300).trim().ifEmpty { "no response body" }
        return "HTTP $statusCode: $detail"
    }

    /** Minimal non-streaming parse, used by the "test connection" button. */
    fun parseCompletion(body: String): WireMessage.Assistant {
        val message = parseJson(body).array("choices").firstOrNull()?.obj("message")
            ?: throw LlmException("Response did not contain a message")
        val calls = message.array("tool_calls").mapIndexed { index, call ->
            val fn = call.obj("function")
            ToolCall(
                id = call.string("id") ?: "call_$index",
                name = fn.string("name").orEmpty(),
                arguments = fn.string("arguments").orEmpty().ifEmpty { "{}" },
            )
        }
        return WireMessage.Assistant(message.string("content").orEmpty(), calls)
    }
}
