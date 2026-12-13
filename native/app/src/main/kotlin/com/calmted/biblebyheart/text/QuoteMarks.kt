package com.calmted.biblebyheart.text

/**
 * The text to learn of a stored text: without the quote marks that have no pair in it. A passage is
 * cut out of its chapter, so speech that opens in it may close outside of it, or the other way round.
 *
 * A quote mark is `"` or `'`, or a character whose [Typeable] twin is one: it opens with a space before it and none
 * after, else it closes. An apostrophe inside a word is none, and one right after a word
 * (`the priests'`) may be either, so it is never dropped, and keeps a mark that opened before it.
 */
fun textToLearn(text: String): String {
    // One character for one, so an index means the same in both.
    val plain = String(CharArray(text.length) { Typeable.twin(text[it])?.singleOrNull() ?: text[it] })
    val unpaired = unpaired(plain, '"') + unpaired(plain, '\'')
    if (unpaired.isEmpty()) return text
    return text.filterIndexed { index, _ -> index !in unpaired }.replace(SPACES, " ").trim()
}

private const val MARKS = "\"'"
private val SPACES = Regex(" {2,}")

/** Where in [text] the [mark]s without a pair stand. The nearest open mark is the one a closing mark closes. */
private fun unpaired(text: String, mark: Char): Set<Int> {
    val open = ArrayDeque<Int>()
    val unpaired = HashSet<Int>()
    var lastUnsure = -1
    text.forEachIndexed { index, character ->
        if (character != mark) return@forEachIndexed
        val before = (index - 1 downTo 0).firstOrNull { text[it] !in MARKS }?.let(text::get)
        val after = (index + 1 until text.length).firstOrNull { text[it] !in MARKS }?.let(text::get)
        val inWord = text.getOrNull(index - 1)?.isLetterOrDigit() == true
        when {
            (before == null || before == ' ' || before == '-') && after != null && after != ' ' -> open.addLast(index)
            mark == '\'' && inWord -> if (after?.isLetterOrDigit() != true) lastUnsure = index
            open.removeLastOrNull() == null -> unpaired += index
        }
    }
    return unpaired + open.filter { it > lastUnsure }
}
