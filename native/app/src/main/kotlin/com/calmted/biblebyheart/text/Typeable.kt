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

    /**
     * The untypeable characters of [text] in whichever of [languages] types the most of it, the
     * first of them on a tie: for a text whose language is not known, such as one typed by hand.
     */
    fun untypeableInAny(text: String, languages: List<BookNameLanguage>): List<String> =
        languages.map { untypeable(text, it) }.minByOrNull { it.size }.orEmpty()

    /**
     * The common characters a keyboard cannot type and the typeable twin each stands for: what
     * a pasted or typed text carries from typography, web pages and other apps. The same dashes,
     * quotes and ellipsis bbh-api folds the text it serves with. A line break becomes a space:
     * passage text is one run of words.
     */
    private val TWINS: Map<Char, String> = buildMap {
        // hyphen, non-breaking hyphen, figure dash, en dash, em dash, horizontal bar, minus sign
        "\u2010\u2011\u2012\u2013\u2014\u2015\u2212".forEach { put(it, "-") }
        // curly, low and high-reversed double quotes, guillemets, double prime
        "\u201C\u201D\u201E\u201F\u00AB\u00BB\u2033".forEach { put(it, "\"") }
        // curly, low and high-reversed single quotes, prime, acute, backtick: the Ukrainian
        // apostrophe arrives as any of these, the modifier letter apostrophe too
        "\u2018\u2019\u201A\u201B\u02BC\u2032\u00B4`".forEach { put(it, "'") }
        // no-break, narrow no-break, thin and figure spaces, tab, line breaks
        "\u00A0\u202F\u2009\u2007\t\n\r".forEach { put(it, " ") }
        put('\u2026', "...")
    }

    /** The typeable twin of [character], or null when it has none (typeable or not). */
    fun twin(character: Char): String? = TWINS[character]

    /** [text] with every character that has a typeable twin turned into it; the rest stays. */
    fun fold(text: String): String = buildString(text.length) {
        text.forEach { character -> append(TWINS[character] ?: character) }
    }

    /**
     * How a character is shown to the person who typed it: itself, or its code point when it
     * draws nothing visible (a space, a control or a format character), `U+200B`.
     */
    fun shown(character: String): String {
        val codePoint = character.codePointAt(0)
        val invisible = Character.isWhitespace(codePoint) || Character.isSpaceChar(codePoint) ||
            Character.isISOControl(codePoint) || Character.getType(codePoint) == Character.FORMAT.toInt()
        return if (invisible) codePointOf(codePoint) else character
    }

    private fun codePointOf(codePoint: Int): String = "U+${Integer.toHexString(codePoint).uppercase().padStart(4, '0')}"

    /** How a character is named in a report: itself and its code point, `"—" (U+2014)`. */
    fun describe(character: String): String =
        "\"$character\" (${codePointOf(character.codePointAt(0))})"
}
