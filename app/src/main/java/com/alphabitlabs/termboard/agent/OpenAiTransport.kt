package com.alphabitlabs.termboard.agent

import com.alphabitlabs.termboard.data.json.parseJson
import com.alphabitlabs.termboard.data.json.string
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Streams `/chat/completions` over `HttpURLConnection`.
 *
 * No HTTP client dependency on purpose: the request is a single POST and the
 * response is a line-delimited stream, both of which the JDK handles. Keeping it
 * here also means the transport can be swapped for a fake in tests.
 */
class OpenAiTransport(
    private val connectTimeoutMs: Int = 20_000,
    private val readTimeoutMs: Int = 120_000,
) : LlmTransport {

    override fun stream(request: LlmRequest): Flow<LlmEvent> = flow {
        val endpoint = OpenAiProtocol.endpoint(request.baseUrl)
        if (endpoint.isEmpty()) throw LlmException("No endpoint configured")

        val connection = try {
            (URL(endpoint).openConnection() as HttpURLConnection)
        } catch (e: IOException) {
            throw LlmException("Bad endpoint: ${e.message}")
        }
        connection.requestMethod = "POST"
        connection.doOutput = true
        connection.connectTimeout = connectTimeoutMs
        connection.readTimeout = readTimeoutMs
        connection.setRequestProperty("Content-Type", "application/json")
        connection.setRequestProperty("Accept", "text/event-stream")
        if (request.apiKey.isNotBlank()) {
            connection.setRequestProperty("Authorization", "Bearer ${request.apiKey}")
        }

        val assembler = OpenAiProtocol.Assembler()
        try {
            val body = OpenAiProtocol.requestBody(request, stream = true).toByteArray()
            connection.outputStream.use { it.write(body) }

            val status = connection.responseCode
            if (status !in 200..299) {
                val errorBody = connection.errorStream?.bufferedReader()?.readText().orEmpty()
                throw LlmException(OpenAiProtocol.errorMessage(status, errorBody), status)
            }

            connection.inputStream.bufferedReader().use { reader ->
                while (true) {
                    val line = reader.readLine() ?: break
                    val payload = OpenAiProtocol.dataPayload(line) ?: continue
                    val chunks = OpenAiProtocol.parseChunks(payload)
                    for (chunk in chunks) {
                        assembler.onChunk(chunk)
                        if (chunk is OpenAiProtocol.Chunk.Text) emit(LlmEvent.Text(chunk.delta))
                    }
                }
            }
            emit(LlmEvent.Completed(assembler.build()))
        } finally {
            connection.disconnect()
        }
    }.flowOn(Dispatchers.IO)

    /**
     * One-shot sanity check used by the settings screen: sends a two-token prompt
     * and reports either the reply or the server's error message.
     */
    suspend fun ping(request: LlmRequest): Int = withTimeoutOrNull(30_000) {
        var bytes = 0
        stream(request.copy(messages = listOf(WireMessage.User("ping")), tools = emptyList()))
            .collect { event ->
                when (event) {
                    is LlmEvent.Text -> bytes += event.delta.length
                    is LlmEvent.Completed -> bytes += event.reply.text.length
                }
            }
        bytes
    } ?: throw LlmException("Timed out after 30s")

    companion object {
        /** Convenience for error bodies that are plain text rather than JSON. */
        internal fun messageOf(body: String): String =
            try {
                parseJson(body).string("message") ?: body
            } catch (_: IllegalArgumentException) {
                body
            }
    }
}
