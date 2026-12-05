package com.calmted.biblebyheart.json

/**
 * Our JSON reader and writer (RFC 8259).
 *
 * Reading is strict: anything that is not JSON is refused with a [JsonException] naming the
 * place, never guessed at. That includes an object naming the same key twice, since two readers
 * could each keep a different one, and nesting deeper than [MAX_DEPTH], which stops hostile input
 * from exhausting the stack.
 *
 * Writing is compact (no spaces) and keeps every character outside the escapes as it is, so the
 * text is UTF-8 when stored or sent as UTF-8.
 */
object Json {
    const val MAX_DEPTH = 256

    fun decode(text: String): JsonValue = Reader(text).readDocument()

    fun encode(value: JsonValue): String = StringBuilder().also { write(value, it) }.toString()

    private fun write(value: JsonValue, out: StringBuilder) {
        when (value) {
            JsonNull -> out.append("null")
            is JsonBoolean -> out.append(value.value)
            is JsonInteger -> out.append(value.value)
            is JsonDecimal -> out.append(value.value)
            is JsonString -> writeString(value.value, out)
            is JsonArray -> {
                out.append('[')
                value.items.forEachIndexed { index, item ->
                    if (index > 0) out.append(',')
                    write(item, out)
                }
                out.append(']')
            }
            is JsonObject -> {
                out.append('{')
                var first = true
                for ((key, item) in value.members) {
                    if (!first) out.append(',')
                    first = false
                    writeString(key, out)
                    out.append(':')
                    write(item, out)
                }
                out.append('}')
            }
        }
    }

    private fun writeString(text: String, out: StringBuilder) {
        out.append('"')
        for (char in text) {
            when (char) {
                '"' -> out.append("\\\"")
                '\\' -> out.append("\\\\")
                '\n' -> out.append("\\n")
                '\r' -> out.append("\\r")
                '\t' -> out.append("\\t")
                '\b' -> out.append("\\b")
                '\u000C' -> out.append("\\f")
                else -> if (char < ' ') {
                    out.append("\\u").append(char.code.toString(16).padStart(4, '0'))
                } else {
                    out.append(char)
                }
            }
        }
        out.append('"')
    }

    private class Reader(private val text: String) {
        private var position = 0
        private var depth = 0

        fun readDocument(): JsonValue {
            val value = readValue()
            skipWhitespace()
            if (position < text.length) fail("text after the value")
            return value
        }

        private fun readValue(): JsonValue {
            skipWhitespace()
            if (position >= text.length) fail("a value is missing")
            return when (val char = text[position]) {
                '{' -> nested { readObject() }
                '[' -> nested { readArray() }
                '"' -> JsonString(readString())
                't' -> readWord("true", JsonBoolean(true))
                'f' -> readWord("false", JsonBoolean(false))
                'n' -> readWord("null", JsonNull)
                else -> if (char == '-' || char in '0'..'9') readNumber() else fail("unexpected '$char'")
            }
        }

        private inline fun nested(read: () -> JsonValue): JsonValue {
            if (++depth > MAX_DEPTH) fail("nested deeper than $MAX_DEPTH")
            return read().also { depth-- }
        }

        private fun readObject(): JsonObject {
            position++
            val members = LinkedHashMap<String, JsonValue>()
            skipWhitespace()
            if (peek() == '}') {
                position++
                return JsonObject(members)
            }
            while (true) {
                skipWhitespace()
                if (peek() != '"') fail("a key is missing")
                val keyAt = position
                val key = readString()
                skipWhitespace()
                expect(':')
                val value = readValue()
                if (members.put(key, value) != null) fail("the key \"$key\" appears twice", keyAt)
                skipWhitespace()
                when (peek()) {
                    ',' -> position++
                    '}' -> {
                        position++
                        return JsonObject(members)
                    }
                    else -> fail("',' or '}' is missing")
                }
            }
        }

        private fun readArray(): JsonArray {
            position++
            val items = ArrayList<JsonValue>()
            skipWhitespace()
            if (peek() == ']') {
                position++
                return JsonArray(items)
            }
            while (true) {
                items.add(readValue())
                skipWhitespace()
                when (peek()) {
                    ',' -> position++
                    ']' -> {
                        position++
                        return JsonArray(items)
                    }
                    else -> fail("',' or ']' is missing")
                }
            }
        }

        private fun readString(): String {
            position++
            val out = StringBuilder()
            while (true) {
                if (position >= text.length) fail("the string is not closed")
                val char = text[position++]
                when {
                    char == '"' -> return out.toString()
                    char == '\\' -> readEscape(out)
                    char < ' ' -> fail("a control character in a string", position - 1)
                    else -> out.append(char)
                }
            }
        }

        private fun readEscape(out: StringBuilder) {
            if (position >= text.length) fail("the string is not closed")
            when (val char = text[position++]) {
                '"' -> out.append('"')
                '\\' -> out.append('\\')
                '/' -> out.append('/')
                'b' -> out.append('\b')
                'f' -> out.append('\u000C')
                'n' -> out.append('\n')
                'r' -> out.append('\r')
                't' -> out.append('\t')
                'u' -> out.append(readHexCode())
                else -> fail("unknown escape '\\$char'", position - 1)
            }
        }

        private fun readHexCode(): Char {
            if (position + 4 > text.length) fail("\\u needs four hex digits")
            var code = 0
            repeat(4) {
                val digit = Character.digit(text[position], 16)
                if (digit < 0) fail("\\u needs four hex digits")
                code = code * 16 + digit
                position++
            }
            return code.toChar()
        }

        private fun readNumber(): JsonValue {
            val start = position
            if (peek() == '-') position++
            when {
                peek() == '0' -> position++
                peek() in '1'..'9' -> skipDigits()
                else -> fail("a digit is missing")
            }
            var whole = true
            if (peek() == '.') {
                whole = false
                position++
                if (peek() !in '0'..'9') fail("a digit is missing")
                skipDigits()
            }
            if (peek() == 'e' || peek() == 'E') {
                whole = false
                position++
                if (peek() == '+' || peek() == '-') position++
                if (peek() !in '0'..'9') fail("a digit is missing")
                skipDigits()
            }
            val literal = text.substring(start, position)
            if (whole) literal.toLongOrNull()?.let { return JsonInteger(it) }
            val value = literal.toDouble()
            if (!value.isFinite()) fail("the number is too large", start)
            return JsonDecimal(value)
        }

        private fun skipDigits() {
            while (peek() in '0'..'9') position++
        }

        private fun readWord(word: String, value: JsonValue): JsonValue {
            if (!text.startsWith(word, position)) fail("unexpected '${text[position]}'")
            position += word.length
            return value
        }

        private fun expect(char: Char) {
            if (peek() != char) fail("'$char' is missing")
            position++
        }

        private fun skipWhitespace() {
            while (position < text.length) {
                when (text[position]) {
                    ' ', '\t', '\n', '\r' -> position++
                    else -> return
                }
            }
        }

        /** The character at the reading position, or a NUL past the end, which no rule accepts. */
        private fun peek(): Char = if (position < text.length) text[position] else '\u0000'

        private fun fail(reason: String, at: Int = position): Nothing = throw JsonException(reason, at)
    }
}

/** Text that is not valid JSON; [position] is the index in the text where reading stopped. */
class JsonException(reason: String, val position: Int) : Exception("$reason at $position")
