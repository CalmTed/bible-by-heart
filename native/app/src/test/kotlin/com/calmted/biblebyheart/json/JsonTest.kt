package com.calmted.biblebyheart.json

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class JsonTest {
    private fun refused(text: String): JsonException =
        assertThrows(JsonException::class.java) { Json.decode(text) }

    @Test
    fun readsEveryKindOfValue() {
        val value = Json.decode(
            """ { "a": [1, -2.5, 3e2, true, false, null], "b": {"c": "d"}, "e": [], "f": {} } """,
        )
        val expected = JsonObject(
            mapOf(
                "a" to JsonArray(
                    listOf(
                        JsonInteger(1),
                        JsonDecimal(-2.5),
                        JsonDecimal(300.0),
                        JsonBoolean(true),
                        JsonBoolean(false),
                        JsonNull,
                    ),
                ),
                "b" to JsonObject(mapOf("c" to JsonString("d"))),
                "e" to JsonArray(emptyList()),
                "f" to JsonObject(emptyMap()),
            ),
        )
        assertEquals(expected, value)
    }

    @Test
    fun writesCompactlyInTheGivenOrder() {
        val value = JsonObject(
            mapOf(
                "z" to JsonInteger(1),
                "a" to JsonArray(listOf(JsonNull, JsonBoolean(true), JsonDecimal(0.5))),
                "m" to JsonObject(emptyMap()),
            ),
        )
        assertEquals("""{"z":1,"a":[null,true,0.5],"m":{}}""", Json.encode(value))
    }

    @Test
    fun keepsTheOrderOfObjectMembers() {
        val text = """{"b":1,"a":2,"c":3}"""
        val value = Json.decode(text)
        assertEquals(listOf("b", "a", "c"), (value as JsonObject).members.keys.toList())
        assertEquals(text, Json.encode(value))
    }

    @Test
    fun wholeNumbersStayExact() {
        val largest = Json.decode(Long.MAX_VALUE.toString())
        assertEquals(JsonInteger(Long.MAX_VALUE), largest)
        assertEquals(JsonInteger(Long.MIN_VALUE), Json.decode(Long.MIN_VALUE.toString()))
        assertEquals(Long.MAX_VALUE.toString(), Json.encode(largest))
        assertEquals("1733356800123", Json.encode(Json.decode("1733356800123")))
    }

    @Test
    fun wholeNumbersBeyondALongReadAsDecimals() {
        assertEquals(JsonDecimal(9.223372036854775808E18), Json.decode("9223372036854775808"))
    }

    @Test
    fun decimalsRoundTrip() {
        listOf(0.1, -2.5, 1e-7, 6.02e23, 1.0).forEach {
            assertEquals(JsonDecimal(it), Json.decode(Json.encode(JsonDecimal(it))))
        }
    }

    @Test
    fun noNumberJsonCannotWrite() {
        assertThrows(IllegalArgumentException::class.java) { JsonDecimal(Double.NaN) }
        assertThrows(IllegalArgumentException::class.java) { JsonDecimal(Double.POSITIVE_INFINITY) }
        refused("1e999")
    }

    @Test
    fun escapesWhatJsonRequiresAndKeepsTheRest() {
        val text = "Він сказав: \"Ось\" \\ шлях\n\t\r\b\u000C\u0001 — Ἰησοῦς 😀"
        val encoded = Json.encode(JsonString(text))
        assertEquals(
            "\"Він сказав: \\\"Ось\\\" \\\\ шлях\\n\\t\\r\\b\\f\\u0001 — Ἰησοῦς 😀\"",
            encoded,
        )
        assertEquals(JsonString(text), Json.decode(encoded))
    }

    @Test
    fun readsEveryEscape() {
        assertEquals(
            JsonString("\"\\/\b\u000C\n\r\tЇ😀"),
            Json.decode("\"\\\"\\\\\\/\\b\\f\\n\\r\\t\\u0407\\ud83d\\ude00\""),
        )
    }

    @Test
    fun aRoundTripGivesBackTheSameValue() {
        val value = JsonObject(
            mapOf(
                "id" to JsonString("a1b2"),
                "tags" to JsonArray(listOf(JsonString("x"), JsonString("y"))),
                "address" to JsonObject(
                    mapOf("book" to JsonInteger(43), "chapter" to JsonInteger(3), "verse" to JsonInteger(16)),
                ),
                "level" to JsonNull,
                "nested" to JsonArray(listOf(JsonArray(listOf(JsonArray(emptyList()))))),
            ),
        )
        assertEquals(value, Json.decode(Json.encode(value)))
    }

    @Test
    fun refusesWhatIsNotJson() {
        listOf(
            "",
            "   ",
            "{",
            "[1,]",
            "[1 2]",
            "{\"a\":1,}",
            "{\"a\" 1}",
            "{a:1}",
            "{'a':1}",
            "01",
            "-",
            "1.",
            ".5",
            "+1",
            "1e",
            "tru",
            "nul",
            "NaN",
            "\"abc",
            "\"\\x\"",
            "\"\\u12\"",
            "\"\\u12g4\"",
            "1 2",
            "[] x",
            "// note\n1",
        ).forEach { text ->
            assertThrows("'$text' is refused", JsonException::class.java) { Json.decode(text) }
        }
    }

    @Test
    fun refusesARawControlCharacterInAString() {
        assertEquals(3, refused("\"ab\ncd\"").position)
    }

    @Test
    fun refusesAKeyNamedTwice() {
        val error = refused("""{"a":1,"b":2,"a":3}""")
        assertEquals(13, error.position)
    }

    @Test
    fun namesWhereReadingStopped() {
        assertEquals(6, refused("[1, 2,]").position)
    }

    @Test
    fun refusesNestingDeeperThanTheLimit() {
        val deepest = "[".repeat(Json.MAX_DEPTH) + "]".repeat(Json.MAX_DEPTH)
        Json.decode(deepest)
        refused("[".repeat(Json.MAX_DEPTH + 1) + "]".repeat(Json.MAX_DEPTH + 1))
        refused("{\"a\":".repeat(Json.MAX_DEPTH + 1) + "1" + "}".repeat(Json.MAX_DEPTH + 1))
    }

    @Test
    fun acceptsOnlyJsonWhitespace() {
        assertEquals(JsonInteger(1), Json.decode(" \t\r\n1\n"))
        refused("\u00A01")
    }
}
