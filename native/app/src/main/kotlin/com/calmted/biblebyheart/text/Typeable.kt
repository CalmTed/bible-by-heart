package com.calmted.biblebyheart.text

import com.calmted.biblebyheart.data.BookNameLanguage

/**
 * The characters passage text may hold, per language: that language's letters, digits, the
 * space and `. , : ; ! ? - ' "`. The top level asks for the passage typed exactly, so every
 * character has to be one a phone keyboard in that language types. A whitelist, never a
 * blacklist: a character nobody thought of is caught, not let through.
 *
 * The same list as bbh-api's, which normalizes the text it serves to it. Written as escapes:
 * a Ukrainian and a Russian letter, or a Cyrillic and a Latin one, can look the same.
 */
object Typeable {
    /** The 33 Ukrainian letters, both cases; the Russian ъ, ы, э and ё are not among them. */
    private const val UKRAINIAN =
        "\u0410-\u0429\u042C\u042E\u042F\u0404\u0406\u0407\u0490" +
            "\u0430-\u0449\u044C\u044E\u044F\u0454\u0456\u0457\u0491"

    /** The 33 Russian letters, both cases; the Ukrainian є, і, ї and ґ are not among them. */
    private const val RUSSIAN = "\u0410-\u042F\u0401\u0430-\u044F\u0451"

    private const val ENGLISH = "A-Za-z"

    /** In every language. The hyphen is last, so it stays a character inside the class. */
    private const val SHARED = "0-9 .,:;!?'\"\\-"

    private val NOT_TYPEABLE: Map<BookNameLanguage, Regex> = mapOf(
        BookNameLanguage.UKRAINIAN to Regex("[^$UKRAINIAN$SHARED]"),
        BookNameLanguage.RUSSIAN to Regex("[^$RUSSIAN$SHARED]"),
        BookNameLanguage.ENGLISH to Regex("[^$ENGLISH$SHARED]"),
    )

    /**
     * The distinct characters of [text] that [language] cannot type, in order of first
     * appearance. A character outside the basic plane comes as one string of two chars.
     */
    fun untypeable(text: String, language: BookNameLanguage): List<String> {
        val notTypeable = NOT_TYPEABLE.getValue(language)
        val found = LinkedHashSet<String>()
        var index = 0
        while (index < text.length) {
            val end = index + Character.charCount(text.codePointAt(index))
            val character = text.substring(index, end)
            if (notTypeable.matches(character)) found += character
            index = end
        }
        return found.toList()
    }

    /** How a character is named in a report: itself and its code point, `"—" (U+2014)`. */
    fun describe(character: String): String =
        "\"$character\" (U+${Integer.toHexString(character.codePointAt(0)).uppercase().padStart(4, '0')})"
}
