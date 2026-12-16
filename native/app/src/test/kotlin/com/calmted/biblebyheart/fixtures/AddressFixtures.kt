package com.calmted.biblebyheart.fixtures

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.address.BookTitles
import com.calmted.biblebyheart.address.Numbering
import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.json.JsonArray
import com.calmted.biblebyheart.json.JsonNull
import com.calmted.biblebyheart.json.JsonValue

/** Addresses read, written, counted and compared, and every book's titles and chapters. */
internal object AddressFixtures {
    private val translations = listOf(null, "ukr-turk", "ukr-hom", "ukr-kul", "ukr-ogi", "rus-syn")

    /** References as people type and share them, the ones refused among them. */
    private val texts = listOf(
        "Gen 1:2", "John 3:16-18", "Gen 1:2-2:3", "GENESIS 1:2-2:3", "john3:16", "ІВАНА 3:16", "иоанна 3:16",
        "For God so loved the world John 3:16 ESV", "Бо так полюбив Бог Івана 3:16", "For God so loved John 3:16",
        "see 1 John 4:8 today", "Judges 1:1", "Psalms 23:1", "1-е Івана 1:9", "regenerate 1:1 please", "Jn. 3:16",
        "Ів. 3:16", "Ів. 3:16 - \"God so loved\"", "For God so loved the world", "John 3", "3:16", "Joel 4:1",
        "Ps 151:1", "Dan 13:1", "Dan 3:100", "John 3:16-4:99", "John 3:0", "John 0:1", "John 3:16-10", "John 3:16-2:1",
        "John 3:16-16", "John 3:16-3:16", "1 Sam 1:1", "3 Царств 8:1-9:3", "Пісня Пісень 2:4", "Об’явлення 22:21",
        "Філип'ян 4:13", "Мт 5:3", "Mt 5:3-12", "Rom 8:28 and", "Psalm 119:105", "Ps 23:1-6", "Jude 1:25",
        "1 Thess 5:16-18", "2Tim 3:16", "Song of Songs 2:4", "Іс. Н 1:9", "Rev 22:20-21", "Malachi 4:6",
        "Матвія 1234:5", "Mark 1:1000", "Jn 3:16　for", "xJohn 3:16", "Луки 2:1-2:52",
    )

    private val addresses = listOf(
        Address(42, 3, 16), Address(42, 3, 16, 3, 18), Address(42, 3, 35, 4, 2), Address(18, 23, 1, 23, 6),
        Address(18, 22, 31, 23, 1), Address(10, 8, 1, 9, 3), Address(26, 3, 1, 4, 1), Address(18, 118, 1, 120, 1),
        Address(0, 1, 1), Address(65, 22, 21), Address(18, 3, 8), Address(18, 3, 9), Address(28, 2, 28, 3, 1),
    )

    private val pairs = listOf(
        Address(42, 3, 16, 3, 18) to Address(42, 3, 19),
        Address(42, 3, 16, 3, 18) to Address(42, 3, 14, 3, 15),
        Address(42, 3, 16, 3, 18) to Address(42, 3, 20),
        Address(42, 3, 16, 3, 18) to Address(42, 3, 18, 3, 19),
        Address(42, 3, 16, 3, 18) to Address(41, 3, 19),
        Address(42, 3, 36) to Address(42, 4, 1, 4, 3),
        Address(42, 3, 35) to Address(42, 4, 1),
        Address(42, 3, 30, 4, 2) to Address(42, 4, 3),
        Address(18, 3, 8) to Address(18, 4, 1),
        Address(18, 3, 9) to Address(18, 4, 1),
        Address(42, 3, 1, 3, 5) to Address(42, 3, 5, 3, 9),
        Address(42, 3, 36, 4, 2) to Address(42, 3, 35),
        Address(42, 4, 18) to Address(43, 3, 15),
    )

    fun cases(): List<JsonValue> {
        val parsed = translations.flatMap { id -> texts.map { parseCase(it, id) } }
        val formatted = addresses.flatMap { address ->
            BookNameLanguage.entries.map { obj("kind" to str("format"), "address" to numbers(address), "language" to str(it.code), "text" to str(address.format(it))) }
        }
        val counted = translations.flatMap { id ->
            val numbering = Numbering.of(id)
            addresses.map { address ->
                obj(
                    "kind" to str("count"),
                    "translation" to str(id),
                    "address" to numbers(address),
                    "verseCount" to int(address.verseCount(numbering)),
                    "verses" to JsonArray(address.verses(numbering).map { (chapter, verse) -> ints(listOf(chapter, verse)) }),
                )
            }
        }
        val compared = translations.flatMap { id ->
            val numbering = Numbering.of(id)
            pairs.map { (a, b) ->
                obj(
                    "kind" to str("pair"),
                    "translation" to str(id),
                    "a" to numbers(a),
                    "b" to numbers(b),
                    "sharesVerse" to bool(a.sharesVerseWith(b)),
                    "isNextTo" to bool(a.isNextTo(b, numbering)),
                    "span" to numbers(a.spanWith(b)),
                    "distance" to int(a.distanceTo(b)),
                )
            }
        }
        val numberings = translations.map { id ->
            val numbering = Numbering.of(id)
            obj(
                "kind" to str("numbering"),
                "translation" to str(id),
                "lastVerses" to JsonArray(
                    (0 until Address.BOOK_COUNT).map { book -> ints((1..numbering.chapterCount(book)).map { numbering.lastVerse(book, it) }) },
                ),
            )
        }
        return parsed + formatted + counted + compared + numberings
    }

    /** Every book's titles and the spellings it is read with, per language. */
    fun titleCases(): List<JsonValue> = BookNameLanguage.entries.flatMap { language ->
        (0 until Address.BOOK_COUNT).map { book ->
            obj(
                "language" to str(language.code),
                "book" to int(book),
                "long" to str(BookTitles.long(book, language)),
                "short" to str(BookTitles.short(book, language)),
                "spellings" to strings(BookTitles.spellings(book, language)),
            )
        }
    }

    private fun parseCase(text: String, translation: String?): JsonValue {
        val parsed = Address.parse(text, Numbering.of(translation))
        return obj(
            "kind" to str("parse"),
            "text" to str(text),
            "translation" to str(translation),
            "address" to (parsed?.let { numbers(it.address) } ?: JsonNull),
            "language" to str(parsed?.language?.code),
            "reference" to str(parsed?.reference),
        )
    }

    private fun numbers(address: Address) = ints(address.numbers().toList())
}
