package com.calmted.biblebyheart.fixtures

import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.json.JsonArray
import com.calmted.biblebyheart.json.JsonDecimal
import com.calmted.biblebyheart.json.JsonNull
import com.calmted.biblebyheart.json.JsonValue
import com.calmted.biblebyheart.text.PassageText
import com.calmted.biblebyheart.text.SentenceContext
import com.calmted.biblebyheart.text.Typeable
import com.calmted.biblebyheart.text.textToLearn

/**
 * How passage text is cut into sentences and words, compared with what was typed, and checked for
 * characters a keyboard cannot type. Positions and lengths count UTF-16 units on both sides.
 */
internal object PassageTextFixtures {
    private fun chr(code: Int): String = String(Character.toChars(code))

    /** Stored passages and pieces of them, with the characters each rule has to handle. */
    private val texts = listOf(
        "", "   ", "...", "one", "A.  B.", "A; b.", "no full stop here",
        "In the beginning was the Word. And the Word was with God! Was the Word God?",
        "One. Two. Three. Four. Five.", "A. B. C. D. E. F.",
        "For God so loved the world,", "  For  God\n\nso\tloved ", "In the beginning\nwas the Word",
        "Бо так Бог полюбив  світ", "all  things   work together",
        "\"For God so loved the world.", "And he said to him, \"You shall love", "\"...and they went.",
        "${chr(0x201C)}For God so loved", "Іди за мною.${chr(0x00BB)}",
        "Він сказав: ${chr(0x00AB)}Іди за мною${chr(0x00BB)}${chr(0x2026)} м${chr(0x2019)}ясо",
        "He said, \"Follow me.\" And he rose.", "\"You have heard that it was said, 'You shall love your neighbor.'\"",
        "Він сказав: -\"Іди за мною\", і той пішов.", "\"Go. He said, \"Come.\" And", "\"it was said, 'Love.' But I say",
        "\"it was said, 'Love\" and", "Love.'\" And then", "the LORD's house and the priests' bread, м'ясо",
        "\"the LORD's house", "one \" two", "' quoted' and 'open", "word -'x' y", "\" \"",
        "God${chr(0x2019)}s word endures", "a${chr(0x2014)}b${chr(0x2019)}c${chr(0x00A0)}d${chr(0x0430)}",
        "${chr(0x0456)}${chr(0x0308)}жа", "${chr(0x0457)}жа", "Light${chr(0x2014)}life${chr(0x2026)} ${chr(0x201C)}Yes${chr(0x201D)}",
        "God${chr(0x00A0)}so\n\tloved${chr(0x202F)}the${chr(0x2009)}world", "Amen 🙏 and ★", "[and] (he* _",
        "${chr(0x00AB)}Об${chr(0x02BC)}єднані${chr(0x00BB)} сім${chr(0x2019)}ї й сім`ї", "ъыэёЫ єіїґ", "one${chr(0x3000)}two${chr(0xFEFF)} three",
        "Слава Богу! Амінь; Так.", "Zero-width${chr(0x200B)}space", "Ісус сказав: \"Я є дорога\"",
    )

    /** What a person may type against a passage: right, wrong, partial, with lookalikes. */
    private val typings = listOf(
        "In the beginning" to "In the beginning,",
        "in the" to "In the",
        "In the bxginning" to "In the beginning",
        "" to "In the beginning",
        "Xn" to "In the beginning",
        "On the" to "In the beginning",
        "In the beginning was the Word" to "In the",
        "God's word" to "God${chr(0x2019)}s word endures",
        "god's" to "God${chr(0x2019)}s",
        "I" to "${chr(0x0406)}сус",
        "${chr(0x0456)}${chr(0x0308)}" to "${chr(0x0457)}жа",
        "He said... and left" to "He said${chr(0x2026)} and left",
        "one two" to "one\ntwo",
        " one two " to "one two",
        "one two" to "one${chr(0x3000)}two",
        "God said: let" to "God said, let",
        "word - word" to "word word",
        "in the begining" to "in the beginning",
        "word" to "words",
        "t" to chr(0x0442),
        chr(0x0456) to chr(0x0457),
        "Бо так Бог" to "Бо так, Бог полюбив світ",
        "Бо, так Бог по" to "Бо так Бог полюбив світ",
        "Бо  так -- Бог" to "Бо так Бог полюбив світ",
        "Бо так Бог полюбив світ!!" to "Бо так Бог полюбив світ",
        "\"Я є\" дорога" to "Я є дорога",
        "Бог любить" to "Бог-любов",
    )

    private val wordPairs = listOf(
        "world" to "world", "world" to "word", "a" to "xyz", "Son" to "son", "evil" to "live", "good." to "good",
        "good," to "good.", "\"good\"" to "good!", "(good)" to "good", "Даниїла" to "даниїла", "good" to "god",
        "Даниїла" to "Даниила", "123" to "123", "123" to "124", "-" to "...", "..." to "...", "" to "",
        "світ" to "сві${chr(0x0442)}", "Ісус" to "Iсус",
    )

    private val ranges = listOf(null, 0..0, 1..1, 2..2, 0..2, 1..2, 2..6, 5..6, 3..3, 4..4, 0..1, 0..4)

    fun cases(): List<JsonValue> {
        val perText = texts.flatMap { text ->
            listOf(
                obj(
                    "kind" to str("text"),
                    "text" to str(text),
                    "textToLearn" to str(textToLearn(text)),
                    "sentences" to strings(PassageText.sentences(text)),
                    "words" to strings(PassageText.words(text)),
                    "wordRanges" to JsonArray(PassageText.wordRanges(text).map { ints(listOf(it.first, it.last + 1)) }),
                    "foldTypeable" to str(PassageText.foldTypeable(text)),
                    "firstWords" to str(PassageText.firstWords(text)),
                    "firstTwoWords" to str(PassageText.firstWords(text, 2)),
                    "fold" to str(Typeable.fold(text)),
                    "untypeable" to obj(*BookNameLanguage.entries.map { it.code to strings(Typeable.untypeable(text, it)) }.toTypedArray()),
                    "untypeableInAny" to strings(Typeable.untypeableInAny(text, listOf(BookNameLanguage.UKRAINIAN) + BookNameLanguage.entries)),
                ),
            )
        }
        val perRange = texts.filter { PassageText.sentences(it).size > 1 }.flatMap { text ->
            ranges.map { range ->
                obj(
                    "kind" to str("range"),
                    "text" to str(text),
                    "range" to (range?.let { ints(listOf(it.first, it.last)) } ?: JsonNull),
                    "rangeText" to str(PassageText.rangeText(text, range)),
                    "rangeDisplayText" to str(PassageText.rangeDisplayText(text, range)),
                    "contextBefore" to context(PassageText.contextBefore(text, range, 3)),
                    "contextAfter" to context(PassageText.contextAfter(text, range, 3)),
                    "contextBeforeOne" to context(PassageText.contextBefore(text, range, 1)),
                    "contextAfterOne" to context(PassageText.contextAfter(text, range, 1)),
                )
            }
        }
        val typed = typings.map { (typed, target) ->
            obj(
                "kind" to str("typed"),
                "typed" to str(typed),
                "target" to str(target),
                "equals" to bool(PassageText.typedEquals(typed, target)),
                "prefixLength" to int(PassageText.typedPrefixLength(typed, target)),
                "fitLength" to int(PassageText.typedFitLength(typed, target)),
                "startsWith" to bool(PassageText.typedStartsWith(target, typed)),
            )
        }
        val words = wordPairs.map { (a, b) ->
            obj(
                "kind" to str("words"),
                "a" to str(a),
                "b" to str(b),
                "sameWord" to bool(PassageText.sameWord(a, b)),
                "similarity" to JsonDecimal(PassageText.wordSimilarity(a, b)),
            )
        }
        val characters = listOf("★", "🙏", chr(0x200B), "\t", chr(0x2003), chr(0x2014), chr(0x00A0), "a", "ї", chr(0xFEFF), chr(0x0085)).map {
            obj("kind" to str("character"), "character" to str(it), "shown" to str(Typeable.shown(it)), "describe" to str(Typeable.describe(it)))
        }
        return perText + perRange + typed + words + characters
    }

    private fun context(context: SentenceContext?): JsonValue =
        context?.let { obj("text" to str(it.text), "truncated" to bool(it.truncated)) } ?: JsonNull
}
