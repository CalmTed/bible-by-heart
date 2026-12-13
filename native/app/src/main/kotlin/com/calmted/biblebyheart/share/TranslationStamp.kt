package com.calmted.biblebyheart.share

import com.calmted.biblebyheart.address.JS_SPACE_CHARS
import com.calmted.biblebyheart.translations.ShippedTranslations
import com.calmted.biblebyheart.translations.TranslationText

/**
 * What [takeSharedTranslation] found: the [text] with the stamp cut out, and the translation the
 * stamp named, null when it named none the person has.
 */
data class SharedStamp(val text: String, val translationId: String?)

/**
 * Reads the translation a share was stamped with and cuts the stamp out. Another Bible app
 * writes its translation's name or code into the share: "John 3:16 ESV", "ESV: In the
 * beginning", "Лк 2:22: \"…\" (Огієнко)". Runs before [sanitizeSharedText], which strips a
 * leading code without saying what it was, so the evidence is read while it is still there.
 */
fun takeSharedTranslation(text: String, known: List<KnownTranslation>): SharedStamp {
    val matches = findNameMatches(text, known)
        .sortedWith(compareBy<NameMatch> { it.start }.thenByDescending { it.end })
    val kept = StringBuilder()
    var taken = 0
    var translationId: String? = null
    for (match in matches) {
        // A name inside a longer name already taken ("Огієнка" in "Переклад Огієнка") is the same
        // stamp, not a second one.
        if (match.start < taken) continue
        kept.append(text, taken, match.start)
        taken = match.end
        if (translationId == null) translationId = match.translationId
    }
    kept.append(text, taken, text.length)
    return SharedStamp(kept.toString(), translationId)
}

// Alias names per shipped translation: the names other apps print for it and its catalogue titles.
// An alias only counts when the person has that translation.
private val ALIASES: List<Pair<String, List<String>>> = listOf(
    TranslationText.ESV to listOf("ESV", "English Standard Version"),
    "ukr-hom" to listOf("Хоменка", "Хоменко", "Переклад Хоменка"),
    "ukr-kul" to listOf("Куліша", "Куліш", "UKRK", "Переклад Куліша та Пулюя"),
    "ukr-ogi" to listOf("Огієнка", "Огієнко", "UBIO", "Переклад Огієнка"),
    ShippedTranslations.TURKONIAK to listOf("Турконяка", "Турконяк", "UTT", "Переклад Турконяка"),
    ShippedTranslations.SYNODAL to listOf("Синодальный перевод", "Синодальный", "Синодальний", "RUSV"),
)

// Translations the app has no text for. Listed so a share carrying one is still cleaned: the verse
// arrives typeable and the person picks the translation themselves.
private val FOREIGN_CODES = listOf(
    "AMP", "AMPC", "ASV", "CEB", "CEV", "CSB", "ERV", "GNT", "GNV", "HCSB", "ICB", "KJV", "MSG",
    "NASB", "NCV", "NET", "NIV", "NIV84", "NKJV", "NLT", "NRSV", "RSV", "TLB", "TPT", "UMT", "WEB", "YLT",
)

// Registered and trademark marks ride along with the name they follow ("ESV®").
private const val TRADEMARK_MARKS = "®™"

// A stamp may sit inside a matched pair of these brackets, which leaves with it.
private val WRAPPERS = listOf('(' to ')', '[' to ']')

// A one-letter name would match half the alphabet of an all-caps verse word.
private const val MIN_NAME_LENGTH = 2

// A stamp that opens a line is followed by a separator or a verse number: "ESV: …", "ESV [1] …".
private val STAMP_OPENER = Regex("^[$JS_SPACE_CHARS]*(?:[:-]|\\[[$JS_SPACE_CHARS]*\\d)")

private val CODE_NAME = Regex("^[A-Z0-9]+$")

private data class KnownName(val name: String, val translationId: String?)

private data class NameMatch(val start: Int, val end: Int, val translationId: String?)

private fun knownNames(known: List<KnownTranslation>): List<KnownName> {
    val ids = known.map { it.id }.toSet()
    val aliases = ALIASES.flatMap { (sourceId, names) ->
        val translationId = sourceId.takeIf { it in ids }
        names.map { KnownName(it, translationId) }
    }
    val named = known.map { translation ->
        KnownName(translation.name.filterNot { it in TRADEMARK_MARKS }.trim(), translation.id)
    }
    return aliases + named + FOREIGN_CODES.map { KnownName(it, null) }
}

private fun findNameMatches(text: String, known: List<KnownTranslation>): List<NameMatch> {
    val matches = mutableListOf<NameMatch>()
    for (name in knownNames(known)) {
        if (name.name.length < MIN_NAME_LENGTH) continue
        // An all-caps code is matched as written, so a verse's "net" is never the NET translation;
        // a spelled-out name is matched however it was written.
        val cased = CODE_NAME.matches(name.name)
        var at = text.indexOf(name.name, 0, ignoreCase = !cased)
        while (at != -1) {
            val start = at
            var end = at + name.name.length
            if (text.getOrNull(end)?.let { it in TRADEMARK_MARKS } == true) end += 1
            val before = text.getOrNull(start - 1)
            val after = text.getOrNull(end)
            if (!isWordChar(before) && !isWordChar(after)) {
                if (WRAPPERS.any { (open, close) -> before == open && after == close }) {
                    matches += NameMatch(start - 1, end + 1, name.translationId)
                    break
                }
                if (isStamp(text, start, end)) {
                    matches += NameMatch(start, end, name.translationId)
                    break
                }
            }
            at = text.indexOf(name.name, end, ignoreCase = !cased)
        }
    }
    return matches
}

// A stamp is allowed where it closes its line ("John 3:16 ESV") or opens one, with a separator or
// a verse number after it, so a verse that starts with the word is left alone.
private fun isStamp(text: String, start: Int, end: Int): Boolean {
    val lineStart = text.lastIndexOf('\n', start - 1) + 1
    val lineBefore = text.substring(lineStart, start)
    val rest = text.substring(end)
    val lineBreak = rest.indexOf('\n')
    val lineAfter = if (lineBreak == -1) rest else rest.substring(0, lineBreak)
    if (lineAfter.isBlank()) return true
    return lineBefore.isBlank() && STAMP_OPENER.containsMatchIn(lineAfter)
}

private fun isWordChar(ch: Char?): Boolean = ch != null && (ch.isLetter() || ch in '0'..'9')
