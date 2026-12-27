package com.calmted.biblebyheart.suggestions

import android.content.res.AssetManager
import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.address.BookTitles
import com.calmted.biblebyheart.address.Numbering
import com.calmted.biblebyheart.address.NumberingTables
import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.data.StoredDataException
import com.calmted.biblebyheart.data.asArray
import com.calmted.biblebyheart.data.asObject
import com.calmted.biblebyheart.data.asString
import com.calmted.biblebyheart.data.asStringOrNull
import com.calmted.biblebyheart.data.required
import com.calmted.biblebyheart.json.Json

/**
 * The curated dataset behind the passage suggestions: which passages people learn, how popular
 * each is among people reading in a language, what each speaks about, and which passages are
 * learned together. bbh-api serves it; the app ships one too, so suggestions work offline (see
 * [SuggestionList]).
 */
class Suggestions private constructor(
    /** Every topic, in the order they are shown; one may have no passages. */
    val themes: List<SuggestionTheme>,
    val passages: List<SuggestedPassage>,
    private val popular: Map<BookNameLanguage, List<SuggestedPassage>>,
    private val together: Map<String, List<SuggestedPassage>>,
) {
    /**
     * The passages suggested to people reading in [language], most popular first. A translation
     * may lack some of them: the caller skips those whose [SuggestedPassage.addressIn] is null.
     */
    fun popular(language: BookNameLanguage): List<SuggestedPassage> = popular[language].orEmpty()

    /**
     * The passages learned together with [passage]. A link counts from both sides; the list is in
     * the order the links are written in the file, whichever passage they are written on.
     */
    fun learnedWith(passage: SuggestedPassage): List<SuggestedPassage> = together[passage.id].orEmpty()

    companion object {
        const val ASSET = "suggestions.json"

        /** The dataset the app ships. It reads a file: run it on the task executor. */
        fun load(assets: AssetManager): Suggestions = read(assets.open(ASSET).bufferedReader().use { it.readText() })

        /**
         * Reads the dataset from its JSON [text]. The dataset is checked whole: an unknown theme or
         * passage, a theme with no name, a verse its numbering does not have, or a passage or theme listed twice is refused with
         * a [StoredDataException], never skipped.
         *
         * A passage's `theme` is one the apps that shipped with a fixed set of them know; where its
         * own is another, `topic` names it.
         */
        fun read(text: String): Suggestions {
            val root = Json.decode(text).asObject()
            val themes = root.required("topics").asArray().map { it.asObject() }.map { row ->
                val code = row.required("code").asString()
                fun name(language: String) = row.required(language).asString().ifBlank { fail("theme '$code' has no name") }
                SuggestionTheme(code, name("en"), name("uk"))
            }
            val themeByCode = themes.associateBy { it.code }
            if (themeByCode.size != themes.size) fail("a theme is listed twice")
            val rows = root.required("passages").asArray().map { it.asObject() }
            val passages = rows.map { row ->
                val id = row.required("id").asString()
                val theme = (row["topic"] ?: row.required("theme")).asString()
                val default = row.required("address").asString()
                val overrides = row["in"]?.asObject()?.members.orEmpty()
                overrides.keys.firstOrNull { it !in OTHER_NUMBERINGS }?.let { fail("$id: no numbering '$it'") }
                val written = (listOf(SuggestedPassage.KJV_NUMBERING) + OTHER_NUMBERINGS).associateWith { numbering ->
                    if (numbering in overrides) overrides.getValue(numbering).asStringOrNull() else default
                }
                SuggestedPassage(
                    id = id,
                    theme = themeByCode[theme] ?: fail("$id: no theme '$theme'"),
                    addresses = written.mapNotNull { (numbering, address) ->
                        address?.let { numbering to address(it, numbering, id) }
                    }.toMap(),
                )
            }
            val byId = passages.associateBy { it.id }
            if (byId.size != passages.size) fail("a passage id is listed twice")
            fun passage(id: String, at: String) = byId[id] ?: fail("$at: no passage '$id'")

            val links = mutableMapOf<String, LinkedHashSet<String>>()
            rows.forEach { row ->
                val id = row.required("id").asString()
                row["with"]?.asArray()?.forEach { linked ->
                    val other = passage(linked.asString(), id).id
                    if (other == id) fail("$id: linked with itself")
                    links.getOrPut(id, ::LinkedHashSet) += other
                    links.getOrPut(other, ::LinkedHashSet) += id
                }
            }

            val popular = root.required("popular").asObject().members.entries.associate { (code, ids) ->
                val language = BookNameLanguage.of(code) ?: fail("no language '$code'")
                val listed = ids.asArray().map { passage(it.asString(), "popular $code") }
                if (listed.toSet().size != listed.size) fail("popular $code: a passage is listed twice")
                language to listed
            }
            return Suggestions(
                themes,
                passages,
                popular,
                links.mapValues { (_, ids) -> ids.map { byId.getValue(it) } },
            )
        }

        /**
         * The numberings besides the KJV's that the dataset gives addresses in: every one the app
         * ships, so no translation's picker is left without passages.
         */
        private val OTHER_NUMBERINGS = NumberingTables.byTranslationId.keys

        /** "John 3:16", "John 3:16-18" or "John 3:16-4:2", with the book's English title. */
        private val ADDRESS = Regex("""(.+) (\d+):(\d+)(?:-(?:(\d+):)?(\d+))?""")

        private val bookByTitle: Map<String, Int> by lazy {
            (0 until Address.BOOK_COUNT).associateBy { BookTitles.long(it, BookNameLanguage.ENGLISH) }
        }

        private fun address(text: String, numbering: String, id: String): Address {
            val match = ADDRESS.matchEntire(text) ?: fail("$id: unreadable address '$text'")
            val (title, startChapter, startVerse, endChapter, endVerse) = match.destructured
            val book = bookByTitle[title] ?: fail("$id: no book '$title'")
            val end = endVerse.ifEmpty { null }
            val address = try {
                Address(
                    book,
                    startChapter.toInt(),
                    startVerse.toInt(),
                    end?.let { endChapter.ifEmpty { startChapter }.toInt() },
                    end?.toInt(),
                )
            } catch (wrong: IllegalArgumentException) {
                fail("$id: '$text': ${wrong.message}")
            }
            val verses = Numbering.of(numbering)
            val endsInside = verses.lastVerse(book, address.endChapter ?: address.startChapter) >=
                (address.endVerse ?: address.startVerse)
            if (verses.lastVerse(book, address.startChapter) < address.startVerse || !endsInside) {
                fail("$id: '$text' is not in the $numbering numbering")
            }
            return address
        }

        private fun fail(reason: String): Nothing = throw StoredDataException("suggestions: $reason")
    }
}
