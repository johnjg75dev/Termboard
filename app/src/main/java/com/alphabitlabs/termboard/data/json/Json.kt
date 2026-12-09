package com.alphabitlabs.termboard.data.json

/**
 * Tiny, dependency-free JSON model.
 *
 * The agent talks to OpenAI-compatible endpoints, which means building request
 * bodies (messages, tool schemas, images) and parsing streamed chunks with
 * nested `tool_calls`. `org.json` is not usable from JVM unit tests (the mockable
 * android.jar stubs it out) and pulling a serialization plugin into the build for
 * this is overkill, so the subset we need lives here: a strict parser, a writer,
 * and small typed accessors. It is small enough to fuzz and it keeps the whole
 * protocol layer testable without a device.
 */
sealed interface Json {

    data class Obj(val fields: Map<String, Json> = emptyMap()) : Json

    data class Arr(val items: List<Json> = emptyList()) : Json

    data class Str(val value: String) : Json

    data class Num(val value: Double) : Json

    data class Bool(val value: Boolean) : Json

    data object Null : Json

    companion object {
        /** Object builder that skips null values, so optional fields stay absent. */
        fun obj(vararg pairs: Pair<String, Json?>): Obj {
            val map = LinkedHashMap<String, Json>()
            pairs.forEach { (key, value) -> if (value != null) map[key] = value }
            return Obj(map)
        }

        fun arr(vararg items: Json): Arr = Arr(items.toList())

        fun of(text: String): Str = Str(text)

        fun of(number: Int): Num = Num(number.toDouble())

        fun of(number: Double): Num = Num(number)

        fun of(value: Boolean): Bool = Bool(value)
    }
}

/* ------------------------------------------------------------------ parsing */

/** Thrown by [parseJson] on malformed input. */
class JsonException(message: String) : IllegalArgumentException(message)

/**
 * Parses [text] into a [Json] tree. Depth is capped so a hostile or broken
 * document cannot blow the stack.
 */
fun parseJson(text: String): Json = JsonReader(text).parseDocument()

private class JsonReader(private val src: String) {
    private var i = 0

    fun parseDocument(): Json {
        val value = readValue(0)
        skipWhitespace()
        if (i != src.length) fail("trailing characters")
        return value
    }

    private fun readValue(depth: Int): Json {
        if (depth > MAX_DEPTH) fail("nesting too deep")
        skipWhitespace()
        if (i >= src.length) fail("unexpected end of input")
        return when (val c = src[i]) {
            '{' -> readObject(depth)
            '[' -> readArray(depth)
            '"' -> Json.Str(readString())
            't' -> {
                expect("true")
                Json.Bool(true)
            }
            'f' -> {
                expect("false")
                Json.Bool(false)
            }
            'n' -> {
                expect("null")
                Json.Null
            }
            else -> if (c == '-' || c in '0'..'9') readNumber() else fail("unexpected '$c'")
        }
    }

    private fun readObject(depth: Int): Json.Obj {
        i++ // {
        skipWhitespace()
        if (i < src.length && src[i] == '}') {
            i++
            return Json.Obj()
        }
        val map = LinkedHashMap<String, Json>()
        while (true) {
            skipWhitespace()
            if (i >= src.length || src[i] != '"') fail("expected object key")
            val key = readString()
            skipWhitespace()
            if (i >= src.length || src[i] != ':') fail("expected ':'")
            i++
            map[key] = readValue(depth + 1)
            skipWhitespace()
            if (i >= src.length) fail("unterminated object")
            when (src[i]) {
                ',' -> i++
                '}' -> {
                    i++
                    return Json.Obj(map)
                }
                else -> fail("expected ',' or '}'")
            }
        }
    }

    private fun readArray(depth: Int): Json.Arr {
        i++ // [
        skipWhitespace()
        if (i < src.length && src[i] == ']') {
            i++
            return Json.Arr()
        }
        val items = mutableListOf<Json>()
        while (true) {
            items += readValue(depth + 1)
            skipWhitespace()
            if (i >= src.length) fail("unterminated array")
            when (src[i]) {
                ',' -> i++
                ']' -> {
                    i++
                    return Json.Arr(items)
                }
                else -> fail("expected ',' or ']'")
            }
        }
    }

    private fun readString(): String {
        i++ // opening quote
        val sb = StringBuilder()
        while (true) {
            if (i >= src.length) fail("unterminated string")
            when (val c = src[i]) {
                '"' -> {
                    i++
                    return sb.toString()
                }
                '\\' -> {
                    i++
                    if (i >= src.length) fail("unterminated escape")
                    when (val esc = src[i]) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (i + 4 >= src.length) fail("truncated \\u escape")
                            val hex = src.substring(i + 1, i + 5)
                            val code = hex.toIntOrNull(16) ?: fail("bad \\u escape")
                            sb.append(code.toChar())
                            i += 4
                        }
                        else -> fail("bad escape '\\$esc'")
                    }
                    i++
                }
                else -> {
                    sb.append(c)
                    i++
                }
            }
        }
    }

    private fun readNumber(): Json.Num {
        val start = i
        if (i < src.length && src[i] == '-') i++
        while (i < src.length && src[i] in '0'..'9') i++
        if (i < src.length && src[i] == '.') {
            i++
            while (i < src.length && src[i] in '0'..'9') i++
        }
        if (i < src.length && (src[i] == 'e' || src[i] == 'E')) {
            i++
            if (i < src.length && (src[i] == '+' || src[i] == '-')) i++
            while (i < src.length && src[i] in '0'..'9') i++
        }
        val raw = src.substring(start, i)
        val value = raw.toDoubleOrNull() ?: fail("bad number '$raw'")
        return Json.Num(value)
    }

    private fun expect(literal: String) {
        if (!src.startsWith(literal, i)) fail("expected '$literal'")
        i += literal.length
    }

    private fun skipWhitespace() {
        while (i < src.length && src[i].let { it == ' ' || it == '\n' || it == '\r' || it == '\t' }) i++
    }

    private fun fail(message: String): Nothing = throw JsonException("JSON at $i: $message")

    private companion object {
        const val MAX_DEPTH = 64
    }
}

/* ------------------------------------------------------------------ writing */

/** Serialises to compact JSON. */
fun Json.toJsonString(): String = buildString { writeTo(this) }

private fun Json.writeTo(out: StringBuilder) {
    when (this) {
        is Json.Obj -> {
            out.append('{')
            var first = true
            fields.forEach { (key, value) ->
                if (!first) out.append(',')
                first = false
                out.appendQuoted(key)
                out.append(':')
                value.writeTo(out)
            }
            out.append('}')
        }
        is Json.Arr -> {
            out.append('[')
            items.forEachIndexed { index, item ->
                if (index > 0) out.append(',')
                item.writeTo(out)
            }
            out.append(']')
        }
        is Json.Str -> out.appendQuoted(value)
        is Json.Num -> out.append(formatNumber(value))
        is Json.Bool -> out.append(if (value) "true" else "false")
        Json.Null -> out.append("null")
    }
}

private fun StringBuilder.appendQuoted(value: String) {
    append('"')
    value.forEach { c ->
        when {
            c == '"' -> append("\\\"")
            c == '\\' -> append("\\\\")
            c == '\n' -> append("\\n")
            c == '\r' -> append("\\r")
            c == '\t' -> append("\\t")
            c == '\b' -> append("\\b")
            c == '\u000C' -> append("\\f")
            c < ' ' -> append("\\u").append(c.code.toString(16).padStart(4, '0'))
            else -> append(c)
        }
    }
    append('"')
}

private fun formatNumber(value: Double): String {
    if (value.isNaN() || value.isInfinite()) return "0"
    val asLong = value.toLong()
    return if (asLong.toDouble() == value && kotlin.math.abs(value) < 1e15) asLong.toString() else value.toString()
}

/* --------------------------------------------------------------- accessors */

fun Json?.asObject(): Json.Obj? = this as? Json.Obj

fun Json?.asArray(): Json.Arr? = this as? Json.Arr

fun Json?.asString(): String? = (this as? Json.Str)?.value

fun Json?.asDouble(): Double? = (this as? Json.Num)?.value

fun Json?.asInt(): Int? = (this as? Json.Num)?.value?.toInt()

fun Json?.asBoolean(): Boolean? = (this as? Json.Bool)?.value

operator fun Json?.get(key: String): Json? = (this as? Json.Obj)?.fields?.get(key)

fun Json?.string(key: String): String? = this[key].asString()

fun Json?.int(key: String): Int? = this[key].asInt()

fun Json?.double(key: String): Double? = this[key].asDouble()

fun Json?.bool(key: String): Boolean? = this[key].asBoolean()

fun Json?.obj(key: String): Json.Obj? = this[key].asObject()

fun Json?.array(key: String): List<Json> = this[key].asArray()?.items ?: emptyList()
