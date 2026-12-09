package com.alphabitlabs.termboard.agent

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AgentEngineTest {

    private val config = AgentConfig(
        baseUrl = "http://127.0.0.1:11434/v1",
        apiKey = "",
        model = "test-model",
        temperature = 0.3,
        systemPrompt = "sys",
        toolsEnabled = false,
        autoApprove = false,
    )

    private class FakeTools(
        private val available: Boolean = true,
        private val outcome: ToolOutcome = ToolOutcome("done"),
    ) : ToolDispatcher {
        val calls = mutableListOf<ToolCall>()

        override fun available(): Boolean = available

        override suspend fun execute(call: ToolCall): ToolOutcome {
            calls += call
            return outcome
        }
    }

    private var scriptIndex = 0
    private val requests = mutableListOf<LlmRequest>()

    @Before
    fun reset() {
        scriptIndex = 0
        requests.clear()
    }

    /** Plays [script] back one reply per request, recording each request. */
    private fun transport(vararg script: WireMessage.Assistant): LlmTransport = LlmTransport { request ->
        requests += request
        flow {
            val reply = script.getOrElse(scriptIndex) { script.last() }
            scriptIndex++
            if (reply.text.isNotEmpty()) emit(LlmEvent.Text(reply.text))
            emit(LlmEvent.Completed(reply))
        }
    }

    /**
     * A context is only valid if every `tool` message follows the assistant
     * message that requested it and every message sits after a user turn.
     */
    private fun assertContextIsWellFormed(request: LlmRequest) {
        val messages = request.messages.filterNot { it is WireMessage.System }
        if (messages.isEmpty()) return
        assertThat(messages.first()).isInstanceOf(WireMessage.User::class.java)
        val requested = mutableSetOf<String>()
        messages.forEach { message ->
            when (message) {
                is WireMessage.Assistant -> requested += message.toolCalls.map { it.id }
                is WireMessage.Tool -> assertThat(requested).contains(message.callId)
                else -> Unit
            }
        }
    }

    @Test
    fun `a plain answer streams and lands in the transcript`() = runTest {
        val engine = AgentEngine(this, transport(WireMessage.Assistant("hello")), FakeTools()) { config }
        engine.send("hi")
        advanceUntilIdle()

        val state = engine.state.value
        assertThat(state.busy).isFalse()
        assertThat(state.error).isNull()
        assertThat(state.entries).containsExactly(
            AgentEntry.User("hi"),
            AgentEntry.Assistant("hello"),
        ).inOrder()
        assertThat(engine.historySize).isEqualTo(2)
        assertContextIsWellFormed(requests.single())
        assertThat(requests.single().model).isEqualTo("test-model")
    }

    @Test
    fun `blank prompts are ignored`() = runTest {
        val engine = AgentEngine(this, transport(WireMessage.Assistant("x")), FakeTools()) { config }
        engine.send("   ")
        advanceUntilIdle()
        assertThat(engine.state.value.entries).isEmpty()
        assertThat(requests).isEmpty()
    }

    @Test
    fun `tool calls run and the loop continues to a final answer`() = runTest {
        val tools = FakeTools()
        val engine = AgentEngine(
            this,
            transport(
                WireMessage.Assistant("let me tap", listOf(ToolCall("c1", "tap", "{\"x\":1,\"y\":2}"))),
                WireMessage.Assistant("done"),
            ),
            tools,
        ) { config.copy(toolsEnabled = true, autoApprove = true) }

        engine.send("tap it")
        advanceUntilIdle()

        assertThat(tools.calls).hasSize(1)
        assertThat(tools.calls.single().name).isEqualTo("tap")
        assertThat(engine.state.value.entries).containsExactly(
            AgentEntry.User("tap it"),
            AgentEntry.Assistant("let me tap"),
            AgentEntry.Tool("tap", "done", true),
            AgentEntry.Assistant("done"),
        ).inOrder()
        assertThat(requests).hasSize(2)
        requests.forEach(::assertContextIsWellFormed)
        // The tool result round trip must carry the assistant call that asked for it.
        assertThat(requests[1].messages.filterIsInstance<WireMessage.Tool>()).hasSize(1)
        assertThat(engine.historySize).isEqualTo(4)
    }

    @Test
    fun `approval gates execution until allowed`() = runTest {
        val tools = FakeTools()
        val engine = AgentEngine(
            this,
            transport(
                WireMessage.Assistant("", listOf(ToolCall("c1", "tap", "{}"))),
                WireMessage.Assistant("ok"),
            ),
            tools,
        ) { config.copy(toolsEnabled = true, autoApprove = false) }

        engine.send("tap")
        advanceUntilIdle()

        assertThat(engine.state.value.pendingApproval?.name).isEqualTo("tap")
        assertThat(engine.state.value.busy).isTrue()
        assertThat(tools.calls).isEmpty()

        engine.approve()
        advanceUntilIdle()

        assertThat(engine.state.value.pendingApproval).isNull()
        assertThat(tools.calls).hasSize(1)
        assertThat(engine.state.value.entries.last()).isEqualTo(AgentEntry.Assistant("ok"))
        assertThat(engine.state.value.busy).isFalse()
    }

    @Test
    fun `declining reports it back instead of acting`() = runTest {
        val tools = FakeTools()
        val engine = AgentEngine(
            this,
            transport(
                WireMessage.Assistant("", listOf(ToolCall("c1", "tap", "{}"))),
                WireMessage.Assistant("understood"),
            ),
            tools,
        ) { config.copy(toolsEnabled = true, autoApprove = false) }

        engine.send("tap")
        advanceUntilIdle()
        engine.deny()
        advanceUntilIdle()

        assertThat(tools.calls).isEmpty()
        val toolEntry = engine.state.value.entries.filterIsInstance<AgentEntry.Tool>().single()
        assertThat(toolEntry.ok).isFalse()
        assertThat(toolEntry.summary).contains("declined")
        assertThat(engine.state.value.entries.last()).isEqualTo(AgentEntry.Assistant("understood"))
        requests.forEach(::assertContextIsWellFormed)
    }

    @Test
    fun `tools disabled means no execution and an explanation`() = runTest {
        val tools = FakeTools()
        val engine = AgentEngine(
            this,
            transport(WireMessage.Assistant("", listOf(ToolCall("c1", "tap", "{}")))),
            tools,
        ) { config.copy(toolsEnabled = false) }

        engine.send("tap")
        advanceUntilIdle()

        assertThat(tools.calls).isEmpty()
        assertThat(engine.state.value.entries.filterIsInstance<AgentEntry.Note>()).isNotEmpty()
        assertThat(engine.state.value.busy).isFalse()
        // Only the first request happened: the loop stopped instead of retrying.
        assertThat(requests).hasSize(1)
    }

    @Test
    fun `missing accessibility service is explained`() = runTest {
        val engine = AgentEngine(
            this,
            transport(WireMessage.Assistant("", listOf(ToolCall("c1", "tap", "{}")))),
            FakeTools(available = false),
        ) { config.copy(toolsEnabled = true) }

        engine.send("tap")
        advanceUntilIdle()

        val note = engine.state.value.entries.filterIsInstance<AgentEntry.Note>().single()
        assertThat(note.text).contains("accessibility")
        assertThat(engine.state.value.busy).isFalse()
    }

    @Test
    fun `tools are only offered to the model when they can run`() = runTest {
        val engine = AgentEngine(this, transport(WireMessage.Assistant("hi")), FakeTools()) { config }
        engine.send("hi")
        advanceUntilIdle()
        assertThat(requests.single().tools).isEmpty()

        val enabled = AgentEngine(
            this,
            transport(WireMessage.Assistant("hi")),
            FakeTools(),
        ) { config.copy(toolsEnabled = true) }
        enabled.send("hi")
        advanceUntilIdle()
        assertThat(requests.last().tools.map { it.name }).contains(ToolSpecs.TAP)
        // Screenshots are opt-in even when tools are on.
        assertThat(requests.last().tools.map { it.name }).doesNotContain(ToolSpecs.TAKE_SCREENSHOT)
    }

    @Test
    fun `the step cap stops a model that keeps calling tools`() = runTest {
        val tools = FakeTools()
        val engine = AgentEngine(
            this,
            transport(WireMessage.Assistant("", listOf(ToolCall("c", "tap", "{}")))),
            tools,
        ) { config.copy(toolsEnabled = true, autoApprove = true, maxSteps = 3) }

        engine.send("loop")
        advanceUntilIdle()

        assertThat(tools.calls).hasSize(3)
        assertThat(engine.state.value.entries.last()).isInstanceOf(AgentEntry.Note::class.java)
        assertThat(engine.state.value.busy).isFalse()
    }

    @Test
    fun `transport failures surface as an error and clear busy`() = runTest {
        val failing = LlmTransport { request ->
            requests += request
            flow { throw LlmException("boom") }
        }
        val engine = AgentEngine(this, failing, FakeTools()) { config }
        engine.send("x")
        advanceUntilIdle()

        assertThat(engine.state.value.error).isEqualTo("boom")
        assertThat(engine.state.value.busy).isFalse()
    }

    @Test
    fun `an unconfigured endpoint fails fast with a readable message`() = runTest {
        val engine = AgentEngine(this, transport(WireMessage.Assistant("x")), FakeTools()) {
            config.copy(model = "")
        }
        engine.send("x")
        advanceUntilIdle()
        assertThat(engine.state.value.error).isEqualTo("Set an endpoint and model first")
        assertThat(engine.state.value.busy).isFalse()
    }

    @Test
    fun `stop cancels and leaves the transcript intact`() = runTest {
        val engine = AgentEngine(
            this,
            transport(WireMessage.Assistant("", listOf(ToolCall("c", "tap", "{}")))),
            FakeTools(),
        ) { config.copy(toolsEnabled = true, autoApprove = false) }

        engine.send("go")
        advanceUntilIdle()
        assertThat(engine.state.value.pendingApproval).isNotNull()

        engine.stop()
        advanceUntilIdle()

        assertThat(engine.state.value.busy).isFalse()
        assertThat(engine.state.value.pendingApproval).isNull()
        assertThat(engine.state.value.entries.first()).isEqualTo(AgentEntry.User("go"))
    }

    @Test
    fun `clear resets transcript and context`() = runTest {
        val engine = AgentEngine(this, transport(WireMessage.Assistant("hi")), FakeTools()) { config }
        engine.send("hello")
        advanceUntilIdle()
        engine.clear()
        assertThat(engine.state.value.entries).isEmpty()
        assertThat(engine.historySize).isEqualTo(0)
    }

    @Test
    fun `long conversations are trimmed to whole turns`() = runTest {
        val engine = AgentEngine(
            this,
            transport(
                WireMessage.Assistant("", listOf(ToolCall("c", "tap", "{}"))),
                WireMessage.Assistant("ok"),
            ),
            FakeTools(),
        ) { config.copy(toolsEnabled = true, autoApprove = true, maxHistory = 4) }

        repeat(4) {
            engine.send("turn $it")
            advanceUntilIdle()
        }

        assertThat(engine.state.value.error).isNull()
        // Four turns, five round trips: the first turn also does a tool round trip.
        assertThat(requests).hasSize(5)
        requests.forEach { request ->
            assertContextIsWellFormed(request)
            val conversation = request.messages.filterNot { it is WireMessage.System }
            assertThat(conversation.size).isAtMost(4)
        }
        // Trimming drops old turns rather than mangling the newest one.
        assertThat(requests.last().messages.filterIsInstance<WireMessage.User>()).isNotEmpty()
    }
}
