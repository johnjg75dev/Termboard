package com.alphabitlabs.termboard.data

import com.alphabitlabs.termboard.data.json.Json
import com.alphabitlabs.termboard.data.json.array
import com.alphabitlabs.termboard.data.json.asString
import com.alphabitlabs.termboard.data.json.bool
import com.alphabitlabs.termboard.data.json.double
import com.alphabitlabs.termboard.data.json.int
import com.alphabitlabs.termboard.data.json.obj
import com.alphabitlabs.termboard.data.json.parseJson
import com.alphabitlabs.termboard.data.json.string
import com.alphabitlabs.termboard.data.json.toJsonString
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class JsonTest {

    @Test
    fun `parses nested values`() {
        val doc = parseJson("""{"a":1,"b":[true,null,"x"],"c":{"d":-2.5},"s":"hi"}""")
        assertThat(doc.int("a")).isEqualTo(1)
        assertThat(doc.array("b")).hasSize(3)
        assertThat(doc.obj("c")?.double("d")).isEqualTo(-2.5)
        assertThat(doc.string("s")).isEqualTo("hi")
        assertThat(doc.array("b")[1].asString()).isNull()
    }

    @Test
    fun `handles escapes`() {
        // Raw string: the backslashes are the JSON escapes, exactly as a server sends them.
        val doc = parseJson("""{"s":"a\"b\\c\n\t\u0041"}""")
        assertThat(doc.string("s")).isEqualTo("a\"b\\c\n\tA")
    }

    @Test
    fun `writes compact json and escapes control characters`() {
        assertThat(Json.Str("a\u0001b\"").toJsonString()).isEqualTo("\"a\\u0001b\\\"\"")
        assertThat(Json.obj("n" to Json.Num(3.0)).toJsonString()).isEqualTo("{\"n\":3}")
        assertThat(Json.obj("x" to null).toJsonString()).isEqualTo("{}")
    }

    @Test
    fun `round trips`() {
        val original = """{"a":[1,2,{"b":"c"}],"d":false,"e":null}"""
        val reencoded = parseJson(parseJson(original).toJsonString()).toJsonString()
        assertThat(reencoded).isEqualTo(original)
    }

    @Test
    fun `rejects malformed documents`() {
        listOf("{", "{\"a\":}", "{} x", "[1,]", "\"unterminated", "tru").forEach { bad ->
            assertThat(runCatching { parseJson(bad) }.isSuccess).isFalse()
        }
    }

    @Test
    fun `depth is capped so hostile input cannot blow the stack`() {
        val deep = "[".repeat(200) + "]".repeat(200)
        assertThat(runCatching { parseJson(deep) }.isSuccess).isFalse()
    }

    @Test
    fun `booleans and arrays of objects`() {
        val doc = parseJson("""{"ok":true,"items":[{"n":1},{"n":2}]}""")
        assertThat(doc.bool("ok")).isTrue()
        assertThat(doc.array("items").map { it.int("n") }).containsExactly(1, 2).inOrder()
    }
}
