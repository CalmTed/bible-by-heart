package com.calmted.biblebyheart.share

import com.calmted.biblebyheart.address.JS_SPACE_CHARS

/*
 * Cleans text shared into the app from other apps (the Android share sheet), so it becomes
 * typeable and parseable. The typing check demands the exact character, so characters the
 * keyboard cannot type (em and en dash, curly quotes, no-break spaces, ellipsis) are folded to
 * their plain equivalents. A share also usually appends a source URL and wraps the verse in
 * quotes or trailing punctuation; those are stripped too.
 */

private const val SPACE_CHARS = JS_SPACE_CHARS

private const val SPACE = "[$SPACE_CHARS]"

// Wrapping pairs to peel off the whole text: straight quotes and guillemets.
private val WRAP_PAIRS = listOf('"' to '"', '\'' to '\'', '«' to '»')

// A translation code as another Bible app stamps it: two to eight capitals and digits,
// optionally with a registered or trademark mark. ESV, KJV, NIV84, NASB95, UCVNTR, ESV®.
private const val CODE = "[A-Z][A-Z0-9]{1,7}[®™]?"

// Only three shapes count as a leading code: "LORD is my shepherd" must keep its all-caps
// word, so a bare capitalised token is not evidence of a code.
private val LEADING_CODE_SHAPES = listOf(
    // "ESV [1] In the beginning": a bracketed verse number right behind it
    Regex("^$CODE[ \\t]+(?=\\[[ \\t]*\\d)"),
    // "ESV: In the beginning" / "ESV - In the beginning"
    Regex("^$CODE[ \\t]*[:-][ \\t]*"),
    // "ESV" alone on the first line
    Regex("^$CODE[ \\t]*\\r?\\n[ \\t]*"),
)

// A verse number as other apps mark it: "[1]", "[ 12 ]", "[3:16]". Digits only: square brackets
// around words are editorial apparatus in the bundled translations ("and [the] LORD said").
private val BRACKETED_VERSE_NUMBER = Regex("\\[[ \\t]*\\d+(?:[ \\t]*[:.][ \\t]*\\d+)?[ \\t]*\\]")

private val URL = Regex("(?:https?://|www\\.)[^$SPACE_CHARS]+", RegexOption.IGNORE_CASE)

private val RUN_OF_SPACES = Regex(" {2,}")

// A dash counts as a dangling separator only where it stands apart from a word: what a share
// leaves once the reference is cut out ("- \"the LORD...\""). A dash touching a word belongs to
// it: a verse range "3:16-17", a hyphenated name.
private val DANGLING_DASH = Regex("^-+(?=$SPACE|\\z)|$SPACE-+\\z")

private val DANGLING_SEPARATORS = Regex("^[$SPACE_CHARS:;,]+|[$SPACE_CHARS:;,]+\\z")

fun sanitizeSharedText(input: String): String {
    var text = input
        .replace('–', '-')
        .replace('—', '-')
        .replace(Regex("[“”„‟]"), "\"")
        .replace(Regex("[‘’‚‛]"), "'")
        .replace("…", "...")
        .replace(Regex("[   ]"), " ")
    text = URL.replace(text, "")
    // The leading code goes before the verse numbers: its "[1]" shape is the evidence of the
    // code, and removing the brackets first would take that evidence away.
    text = stripLeadingTranslationCode(text.trimStart())
    text = BRACKETED_VERSE_NUMBER.replace(text, "")
    text = RUN_OF_SPACES.replace(text, " ").trim()
    // Peel quotes and separators alternately until stable: a separator can hide a quote and the
    // other way round ("\"John 3:16\",").
    var changed = true
    while (changed) {
        val before = text
        text = stripWrappingQuotes(text)
        text = DANGLING_SEPARATORS.replace(text, "")
        text = DANGLING_DASH.replace(text, "")
        changed = text != before
    }
    return text
}

private fun stripLeadingTranslationCode(input: String): String {
    val shape = LEADING_CODE_SHAPES.firstOrNull { it.containsMatchIn(input) } ?: return input
    return shape.replaceFirst(input, "")
}

private fun stripWrappingQuotes(input: String): String {
    var text = input.trim()
    var changed = true
    while (changed) {
        changed = false
        for ((open, close) in WRAP_PAIRS) {
            if (text.length >= 2 && text.first() == open && text.last() == close) {
                val inner = text.substring(1, text.length - 1)
                // Only peel when the quote does not also appear inside: otherwise the ends
                // belong to two separate quoted spans.
                val encloses = if (open == close) {
                    !inner.contains(open)
                } else {
                    !inner.contains(open) && !inner.contains(close)
                }
                if (encloses) {
                    text = inner.trim()
                    changed = true
                    break
                }
            }
        }
    }
    return text
}
