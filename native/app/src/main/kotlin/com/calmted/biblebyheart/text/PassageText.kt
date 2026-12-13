package com.calmted.biblebyheart.text

import java.text.Normalizer
import kotlin.math.abs

/** A few sentences shown around a range; [truncated] means more were left out on that side. */
data class SentenceContext(val text: String, val truncated: Boolean) {
    /** As read before the range: "…" after it points at the range, "…" in front where more was left out. */
    fun shownBefore(): String = (if (truncated) "$ELLIPSIS " else "") + text + " $ELLIPSIS"

    /** As read after the range: "…" in front points back at the range, "…" after it where more was left out. */
    fun shownAfter(): String = "$ELLIPSIS " + text + (if (truncated) " $ELLIPSIS" else "")

    private companion object {
        const val ELLIPSIS = "…"
    }
}

/**
 * Everything the app knows about the text of a passage: its sentences, its words, and how what
 * the person typed is compared with it. Test generators and the screens that show a test both
 * ask here, so a stored sentence range or word index means the same text on both sides.
 *
 * A sentence range is an [IntRange] of sentence indexes, first and last included; null means
 * the whole passage.
 */
object PassageText {
    /** How many words a test shows as the prompt when it shows the opening instead of the address. */
    const val FIRST_FEW_WORDS = 4

    /** A sentence is a run of text up to and including its closing punctuation. */
    private val SENTENCE = Regex("[^.!?;]+[.!?;]*")

    /** Whitespace as a person sees it: also the Unicode spaces a stored text may carry. */
    private const val WHITESPACE = "[\\s\\p{Z}\\uFEFF]"
    private val WHITESPACE_RUN = Regex("$WHITESPACE+")
    private val WHITESPACE_RUN_OF_TWO = Regex("$WHITESPACE{2,}")

    /** What parts the words of [words]: a run of whitespace, or one plain space. */
    private val WORD_GAP = Regex("$WHITESPACE{2,}| ")

    private val NOT_LETTER_OR_DIGIT = Regex("[^\\p{L}\\p{N}]")

    /** Punctuation the typed comparison never grades, plus the ellipsis the 1:1 fold cannot carry. */
    private val IGNORED_PUNCTUATION = Regex("[-,.:;!?'\"…]")

    /**
     * Each entry is what the keyboard produces and the characters that look exactly like it.
     * Written as escapes: half are invisible in an editor, the other half look identical on
     * purpose. Strictly one character for one, so folding keeps the length of the composed text
     * and an index in the folded text is the same index in the composed one.
     *
     * Only Cyrillic letters identical to a Latin one in both cases are here, and no two fold
     * onto the same Latin letter, so two different Ukrainian letters never become equal.
     */
    private val TYPING_EQUIVALENTS: List<Pair<Char, String>> = listOf(
        // hyphen, non-breaking hyphen, figure dash, en dash, em dash, horizontal bar, minus sign
        '-' to "‐‑‒–—―−",
        // curly, low and high-reversed double quotes, guillemets, double prime
        '"' to "“”„‟«»″",
        // curly, low and high-reversed single quotes, prime, acute, backtick: the Ukrainian
        // apostrophe arrives as any of these
        '\'' to "‘’‚‛′´`",
        // spaces that are not the space bar: no-break, narrow no-break, thin, figure, tab
        ' ' to "    \u0009",
        'a' to "а", 'A' to "А",
        'c' to "с", 'C' to "С",
        'e' to "е", 'E' to "Е",
        'i' to "і", 'I' to "І",
        'o' to "о", 'O' to "О",
        'p' to "р", 'P' to "Р",
        'x' to "х", 'X' to "Х",
        'y' to "у", 'Y' to "У",
    )

    private val LOOKALIKES: Map<Char, Char> =
        TYPING_EQUIVALENTS.flatMap { (plain, lookalikes) -> lookalikes.map { it to plain } }.toMap()

    /** The sentences of [text], closing punctuation kept, trimmed, empty ones dropped. */
    fun sentences(text: String): List<String> =
        SENTENCE.findAll(text).map { it.value.trim() }.filter { it.isNotEmpty() }.toList()

    /** Sentences joined back into readable text. */
    fun joinSentences(sentences: List<String>): String = sentences.joinToString(" ")

    /** The text a sentence [range] points at: what the person has to recall. */
    fun rangeText(text: String, range: IntRange?): String {
        if (range == null) return text
        return joinSentences(sentences(text).within(range.first, range.last + 1))
    }

    /** The same slice for reading: "..." on each side the passage continues beyond it. */
    fun rangeDisplayText(text: String, range: IntRange?): String {
        if (range == null) return text
        val all = sentences(text)
        val start = range.first.coerceIn(0, all.size)
        val end = (range.last + 1).coerceIn(start, all.size)
        if (start == end) return ""
        val before = if (start == 0) "" else "..."
        val after = if (end == all.size) "" else "..."
        return before + joinSentences(all.within(start, end)) + after
    }

    /** Up to [maxSentences] sentences before [range]; null when nothing comes before it. */
    fun contextBefore(text: String, range: IntRange?, maxSentences: Int): SentenceContext? {
        val all = sentences(text)
        val start = range?.first?.coerceAtMost(all.size) ?: return null
        if (start <= 0) return null
        val truncated = start > maxSentences
        val from = if (truncated) start - maxSentences else 0
        return SentenceContext(joinSentences(all.within(from, start)), truncated)
    }

    /** Up to [maxSentences] sentences after [range]; null when nothing comes after it. */
    fun contextAfter(text: String, range: IntRange?, maxSentences: Int): SentenceContext? {
        val all = sentences(text)
        val end = range?.last?.plus(1) ?: return null
        if (end >= all.size) return null
        val until = minOf(end + maxSentences, all.size)
        return SentenceContext(joinSentences(all.within(end, until)), truncated = until < all.size)
    }

    /** The items from [from] until [until], cut to the list: a range outlives an edited text. */
    private fun List<String>.within(from: Int, until: Int): List<String> {
        val start = from.coerceIn(0, size)
        return subList(start, until.coerceIn(start, size))
    }

    /**
     * The words of [text], as stored word indexes mean them: runs of whitespace collapse, so
     * index N is the same word for the generator and for the screen.
     */
    fun words(text: String): List<String> {
        val collapsed = text.replace(WHITESPACE_RUN_OF_TWO, " ").trim()
        return if (collapsed.isEmpty()) emptyList() else collapsed.split(" ")
    }

    /** Where each of the [words] of [text] stands in [text] itself, so a word index marks the word as shown. */
    fun wordRanges(text: String): List<IntRange> {
        val ranges = ArrayList<IntRange>()
        var start = 0
        fun take(until: Int) {
            var from = start
            var to = until
            while (from < to && text[from].isWhitespace()) from++
            while (to > from && text[to - 1].isWhitespace()) to--
            if (from < to) ranges += from until to
        }
        for (gap in WORD_GAP.findAll(text)) {
            take(gap.range.first)
            start = gap.range.last + 1
        }
        take(text.length)
        return ranges
    }

    /**
     * Whether two words are the same word to read and to type: only letters and digits count,
     * case does not. Equality of letters, not similarity: a misspelling is still a different
     * word. Two words with no letters at all are never the same word.
     */
    fun sameWord(a: String, b: String): Boolean {
        val left = lettersOf(a)
        return left.isNotEmpty() && left == lettersOf(b)
    }

    private fun lettersOf(word: String): String = word.replace(NOT_LETTER_OR_DIGIT, "").lowercase()

    /**
     * [text] composed (a letter written as base + combining mark becomes one character), then
     * every lookalike folded to the character a keyboard has, one character for one.
     */
    fun foldTypeable(text: String): String {
        val composed = Normalizer.normalize(text, Normalizer.Form.NFC)
        return String(CharArray(composed.length) { LOOKALIKES[composed[it]] ?: composed[it] })
    }

    /** The comparison form: folded, case-blind, ungraded punctuation dropped, whitespace collapsed. */
    private fun typedForm(text: String): String =
        foldTypeable(text).lowercase().replace(IGNORED_PUNCTUATION, "").replace(WHITESPACE_RUN, " ").trim()

    /** Whether what was typed is the passage, lookalikes, case and ungraded punctuation forgiven. */
    fun typedEquals(typed: String, target: String): Boolean = typedForm(typed) == typedForm(target)

    /**
     * How many characters of [target] were typed right from the start, lookalikes and case
     * forgiven. Counted in the composed target, [foldTypeable]'s length.
     */
    fun typedPrefixLength(typed: String, target: String): Int {
        val foldedTyped = foldTypeable(typed)
        val foldedTarget = foldTypeable(target)
        val limit = minOf(foldedTyped.length, foldedTarget.length)
        var matched = 0
        while (matched < limit && foldedTyped[matched].lowercaseChar() == foldedTarget[matched].lowercaseChar()) {
            matched++
        }
        return matched
    }

    /**
     * How many characters of [typed] fit [target] from the start, forgiving what [typedEquals]
     * forgives: lookalikes, case, and the ungraded punctuation, skipped on either side. Counted
     * in [typed], composed.
     */
    fun typedFitLength(typed: String, target: String): Int {
        val (typedForm, ends) = comparedWithEnds(typed)
        val targetForm = comparedWithEnds(target).first
        var matched = 0
        while (matched < typedForm.length && matched < targetForm.length && typedForm[matched] == targetForm[matched]) matched++
        return when {
            matched == typedForm.length -> typed.length
            matched == 0 -> 0
            else -> ends[matched - 1]
        }
    }

    /**
     * [text] in the comparison form, built one character at a time, and for each of its characters
     * where in the composed [text] the character it came from ends.
     */
    private fun comparedWithEnds(text: String): Pair<String, IntArray> {
        val folded = foldTypeable(text)
        val form = StringBuilder()
        val ends = ArrayList<Int>()
        folded.forEachIndexed { index, character ->
            when {
                IGNORED_PUNCTUATION.matches(character.toString()) -> Unit
                WHITESPACE_RUN.matches(character.toString()) -> if (form.isNotEmpty() && form.last() != ' ') {
                    form.append(' ')
                    ends += index + 1
                }
                else -> {
                    form.append(character.lowercaseChar())
                    ends += index + 1
                }
            }
        }
        return form.toString() to ends.toIntArray()
    }

    /** Whether [target] begins with everything [typed] so far, forgiving as [typedPrefixLength]. */
    fun typedStartsWith(target: String, typed: String): Boolean =
        typedPrefixLength(typed, target) == foldTypeable(typed).length

    /**
     * How alike two words look, above 0 and up to 1: half from the distinct characters they
     * share against the longer one's length, half from how close their lengths are. Case and
     * punctuation count. Equal words are 1, and so are two different words of the same letters.
     */
    fun wordSimilarity(a: String, b: String): Double {
        if (a == b) return 1.0
        val longer = maxOf(a.length, b.length).toDouble()
        val shared = a.toSet().intersect(b.toSet()).size
        return 0.5 * shared / longer + 0.5 * (1 - abs(a.length - b.length) / longer)
    }

    /** The opening [count] words, trailing space kept: the person types on from there. */
    fun firstWords(text: String, count: Int = FIRST_FEW_WORDS): String =
        text.split(" ").take(count).joinToString(" ") + " "
}
