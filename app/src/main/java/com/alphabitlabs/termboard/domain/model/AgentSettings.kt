package com.alphabitlabs.termboard.domain.model

/**
 * Where the agent sends its requests.
 *
 * Everything speaks the OpenAI-compatible `/chat/completions` shape, which is
 * what Ollama, llama.cpp's server, LM Studio, vLLM, OpenRouter, Groq, Together
 * and OpenAI itself all expose. That is what makes "local or remote" a URL and a
 * model name rather than a separate code path per vendor.
 */
enum class AgentEndpointPreset(
    val id: String,
    val label: String,
    val baseUrl: String,
    val model: String,
    val local: Boolean,
) {
    OLLAMA("ollama", "Ollama (local)", "http://127.0.0.1:11434/v1", "llama3.1", true),
    LM_STUDIO("lmstudio", "LM Studio (local)", "http://127.0.0.1:1234/v1", "local-model", true),
    LLAMA_CPP("llamacpp", "llama.cpp server", "http://127.0.0.1:8080/v1", "local-model", true),
    OPENAI("openai", "OpenAI", "https://api.openai.com/v1", "gpt-4o-mini", false),
    OPENROUTER("openrouter", "OpenRouter", "https://openrouter.ai/api/v1", "", false),
    CUSTOM("custom", "Custom", "", "", false);

    companion object {
        fun fromId(id: String): AgentEndpointPreset = entries.firstOrNull { it.id == id } ?: CUSTOM
    }
}

/**
 * Everything the in-keyboard agent needs to talk to a model.
 *
 * Defaults are deliberately inert: the panel is off, no endpoint, and tools
 * require both an explicit switch and the accessibility service.
 */
data class AgentSettings(
    val enabled: Boolean = false,
    val baseUrl: String = "",
    val apiKey: String = "",
    val model: String = "",
    val temperature: Float = DEFAULT_TEMPERATURE,
    val systemPrompt: String = DEFAULT_SYSTEM_PROMPT,
    /** Allow the model to read the screen and drive the UI. Off by default. */
    val toolsEnabled: Boolean = false,
    /** Send screenshots (vision models only). Off by default. */
    val visionEnabled: Boolean = false,
    /** Execute tool calls without asking first. Off by default: every action is confirmed. */
    val autoApprove: Boolean = false,
    val presetId: String = AgentEndpointPreset.CUSTOM.id,
) {
    /** True when a request could actually be attempted. */
    val configured: Boolean get() = baseUrl.isNotBlank() && model.isNotBlank()

    /** A localhost/private-network endpoint, shown in the UI as "stays on device". */
    val isLocal: Boolean
        get() {
            val authority = baseUrl.substringAfter("://", baseUrl).substringBefore('/').substringBefore('@')
            val host = if (authority.startsWith("[")) {
                authority.substringBefore(']').removePrefix("[")
            } else {
                authority.substringBefore(':')
            }
            if (host.isEmpty() || host.equals("localhost", true) || host == "::1") return true
            val octets = host.split('.')
            if (octets.size != 4) return false
            val a = octets[0].toIntOrNull() ?: return false
            val b = octets[1].toIntOrNull() ?: return false
            return a == 127 || a == 10 || (a == 192 && b == 168) || (a == 172 && b in 16..31)
        }

    companion object {
        const val DEFAULT_TEMPERATURE = 0.3f
        const val MAX_TOOL_STEPS = 8

        val DEFAULT_SYSTEM_PROMPT = """
            You are Termboard's built-in assistant, living inside an Android keyboard.
            You help the user type, navigate apps and get things done on their device.
            Keep answers short: they are shown in a small panel next to the keyboard.
            When you need information from the screen, call get_screen_tree (read it
            before acting). Prefer one small action at a time, then re-read the screen
            to verify. Never invent coordinates: use the bounds reported by the tree.
        """.trimIndent()
    }
}
