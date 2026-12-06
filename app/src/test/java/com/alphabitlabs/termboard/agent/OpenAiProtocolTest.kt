package com.alphabitlabs.termboard.agent

import com.alphabitlabs.termboard.data.json.array
import com.alphabitlabs.termboard.data.json.bool
import com.alphabitlabs.termboard.data.json.get
import com.alphabitlabs.termboard.data.json.obj
import com.alphabitlabs.termboard.data.json.parseJson
import com.alphabitlabs.termboard.data.json.string
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class OpenAiProtocolTest {

    private val request = LlmRequest(
        baseUrl = "http://127.0.0.1:11434/v1/",
        apiKey = "k",
        model = "llama3.1",
        temperature = 0.3,
        messages = listOf(
            WireMessage.System("sys"),
            WireMessage.User("hi"),
            WireMessage.Assistant("", listOf(ToolCall("c1", "tap", "{\"x\":1}"))),
            WireMessage.Tool("c1", "tap", "ok"),
        ),
        tools = listOf(ToolSpecs.tap),
    )

    @Test
    fun `endpoint is normalised`() {
        assertThat(OpenAiProtocol.endpoint("http://h:1/v1")).isEqualTo("http://h:1/v1/chat/completions")
        assertThat(OpenAiProtocol.endpoint("http://h:1/v1/")).isEqualTo("http://h:1/v1/chat/completions")
        assertThat(OpenAiProtocol.endpoint("http://h:1/v1/chat/completions"))
            .isEqualTo("http://h:1/v1/chat/completions")
    }

    @Test
    fun `request body carries messages, tools and streaming`() {
        val body = parseJson(OpenAiProtocol.requestBody(request))
        assertThat(body.string("model")).isEqualTo("llama3.1")
        assertThat(body.bool("stream")).isTrue()
        assertThat(body.array("messages")).hasSize(4)
        assertThat(body.array("tools")).hasSize(1)
        assertThat(body.string("tool_choice")).isEqualTo("auto")
    }

    @Test
    fun `tool call messages use the wire shape`() {
        val messages = parseJson(OpenAiProtocol.requestBody(request)).array("messages")
        val assistant = messages[2]
        assertThat(assistant["content"]).isNull()
        val call = assistant.array("tool_calls").single()
        assertThat(call.string("id")).isEqualTo("c1")
        assertThat(call.string("type")).isEqualTo("function")
        assertThat(call.obj("function")?.string("name")).isEqualTo("tap")
        assertThat(messages[3].string("role")).isEqualTo("tool")
        assertThat(messages[3].string("tool_call_id")).isEqualTo("c1")
    }

    @Test
    fun `images become content parts`() {
        val body = OpenAiProtocol.requestBody(
            request.copy(messages = listOf(WireMessage.User("look", "QUJD"))),
        )
        val parts = parseJson(body).array("messages").single().array("content")
        assertThat(parts).hasSize(2)
        assertThat(parts[1].obj("image_url")?.string("url")).isEqualTo("data:image/png;base64,QUJD")
    }

    @Test
    fun `sse payloads are extracted and comments ignored`() {
        assertThat(OpenAiProtocol.dataPayload("data: {\"a\":1}")).isEqualTo("{\"a\":1}")
        assertThat(OpenAiProtocol.dataPayload("data:{\"a\":1}")).isEqualTo("{\"a\":1}")
        assertThat(OpenAiProtocol.dataPayload(": keep-alive")).isNull()
        assertThat(OpenAiProtocol.dataPayload("event: ping")).isNull()
        assertThat(OpenAiProtocol.dataPayload("")).isNull()
    }

    @Test
    fun `done marker ends the stream`() {
        val chunk = OpenAiProtocol.parseChunks("[DONE]").single()
        assertThat(chunk).isInstanceOf(OpenAiProtocol.Chunk.Finished::class.java)
    }

    @Test
    fun `fragmented tool calls are reassembled`() {
        val assembler = OpenAiProtocol.Assembler()
        listOf(
            """{"choices":[{"delta":{"content":"Hel"}}]}""",
            """{"choices":[{"delta":{"content":"lo"}}]}""",
            """{"choices":[{"delta":{"tool_calls":[{"index":0,"id":"call_a","function":{"name":"tap","arguments":"{\"x\":"}}]}}]}""",
            """{"choices":[{"delta":{"tool_calls":[{"index":0,"function":{"arguments":"10,\"y\":20}"}}]}}]}""",
            """{"choices":[{"delta":{},"finish_reason":"tool_calls"}]}""",
            "{ truncated",
        ).forEach { payload ->
            OpenAiProtocol.parseChunks(payload).forEach(assembler::onChunk)
        }
        val reply = assembler.build()
        assertThat(reply.text).isEqualTo("Hello")
        assertThat(reply.toolCalls).hasSize(1)
        assertThat(reply.toolCalls.single().name).isEqualTo("tap")
        assertThat(reply.toolCalls.single().arguments).isEqualTo("{\"x\":10,\"y\":20}")
        assertThat(reply.toolCalls.single().id).isEqualTo("call_a")
    }

    @Test
    fun `parallel tool calls keep their order`() {
        val assembler = OpenAiProtocol.Assembler()
        listOf(
            """{"choices":[{"delta":{"tool_calls":[{"index":1,"id":"b","function":{"name":"home","arguments":"{}"}}]}}]}""",
            """{"choices":[{"delta":{"tool_calls":[{"index":0,"id":"a","function":{"name":"tap","arguments":"{}"}}]}}]}""",
        ).forEach { payload -> OpenAiProtocol.parseChunks(payload).forEach(assembler::onChunk) }
        assertThat(assembler.build().toolCalls.map { it.name }).containsExactly("tap", "home").inOrder()
    }

    @Test
    fun `error bodies are turned into readable messages`() {
        assertThat(OpenAiProtocol.errorMessage(401, """{"error":{"message":"bad key"}}"""))
            .isEqualTo("HTTP 401: bad key")
        assertThat(OpenAiProtocol.errorMessage(500, "")).isEqualTo("HTTP 500: no response body")
        assertThat(OpenAiProtocol.errorMessage(404, "not found")).isEqualTo("HTTP 404: not found")
    }

    @Test
    fun `non streaming completions parse`() {
        val reply = OpenAiProtocol.parseCompletion(
            """{"choices":[{"message":{"role":"assistant","content":"pong"}}]}""",
        )
        assertThat(reply.text).isEqualTo("pong")
        assertThat(reply.toolCalls).isEmpty()
    }
}
