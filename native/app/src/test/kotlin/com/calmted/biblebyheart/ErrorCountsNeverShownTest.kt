package com.calmted.biblebyheart

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The count of errors is stored and used inside the app, never shown. These checks hold the
 * screens to it: no text that carries a number speaks of errors, and a test's errors are read
 * only by the logic that stores them or turns them into guidance, none of which draws anything.
 */
class ErrorCountsNeverShownTest {
    private val sources = File("src/main/kotlin/com/calmted/biblebyheart")
    private val stringFiles = listOf("values", "values-uk").map { File("src/main/res/$it/strings.xml") }

    @Test
    fun noTextThatCarriesAValueSpeaksOfErrors() {
        val texts = stringFiles.flatMap { texts(it.readText()) }
        assertTrue("the strings were not found", texts.count { PLACEHOLDER.containsMatchIn(it.second) } > 50)
        val speaking = texts.filter { (_, text) ->
            PLACEHOLDER.containsMatchIn(text) && speaksOfErrors(text)
        }
        assertEquals(emptyList<Pair<String, String>>(), speaking)
    }

    @Test
    fun aTextAboutErrorsWithAValueIsCaught() {
        assertTrue(speaksOfErrors("Errors: %1\$d"))
        assertTrue(speaksOfErrors("Помилок: %1\$d"))
        assertTrue(speaksOfErrors("%1\$d slips"))
        assertTrue(!speaksOfErrors("%1\$d clean runs in a row"))
        assertTrue(!speaksOfErrors("Ще %1\$d проходження без помилок"))
        val strings = """<string name="a">%1${'$'}d mistakes</string><plurals name="b">
            <item quantity="one">%1${'$'}d хиба</item></plurals>"""
        assertEquals(listOf("a", "b"), texts(strings).map { it.first })
    }

    @Test
    fun onlyTheLogicReadsATestsErrors() {
        val readers = sources.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .filter { ERROR_FIELDS.containsMatchIn(it.readText()) }
            .map { it.relativeTo(sources).invariantSeparatorsPath }
            .toSet()
        assertTrue("the sources were not found", "data/HistoryEntry.kt" in readers)
        assertEquals(ERROR_READERS, readers)
        for (path in readers) {
            val drawing = File(sources, path).readLines().filter { line -> DRAWING_IMPORTS.any { line.startsWith(it) } }
            assertEquals("$path draws", emptyList<String>(), drawing)
        }
    }

    /** Each string's name and text, and each plural's name with every one of its texts. */
    private fun texts(xml: String): List<Pair<String, String>> {
        val strings = STRING.findAll(xml).map { it.groupValues[1] to it.groupValues[2] }
        val plurals = PLURALS.findAll(xml).flatMap { plural ->
            ITEM.findAll(plural.groupValues[2]).map { plural.groupValues[1] to it.groupValues[1] }
        }
        return (strings + plurals).toList()
    }

    private fun speaksOfErrors(text: String): Boolean {
        val lower = NO_ERRORS.fold(text.lowercase()) { rest, phrase -> rest.replace(phrase, "") }
        return ERROR_WORDS.any { it in lower }
    }

    private companion object {
        val STRING = Regex("""<string name="([^"]+)"[^>]*>(.*?)</string>""", RegexOption.DOT_MATCHES_ALL)
        val PLURALS = Regex("""<plurals name="([^"]+)"[^>]*>(.*?)</plurals>""", RegexOption.DOT_MATCHES_ALL)
        val ITEM = Regex("""<item quantity="[^"]+">(.*?)</item>""", RegexOption.DOT_MATCHES_ALL)

        /** A value put into the text: a number or a text that could be one. */
        val PLACEHOLDER = Regex("""%(\d+\$)?[ds]""")

        /** Word stems for errors, in English and Ukrainian. */
        val ERROR_WORDS = listOf(
            "error", "mistake", "wrong", "slip", "missed", "fail", "incorrect",
            "помил", "хиб", "невірн", "неправильн", "пропущ", "спотк",
        )

        /** Phrases that name no error at all ("a run without errors"). */
        val NO_ERRORS = listOf("без помилок")

        /** The fields of a history entry that hold its errors. */
        val ERROR_FIELDS = Regex("""\b(errorCount|errorKinds|wrongAddresses|wrongPassageIds|wrongWords)\b""")

        /**
         * The files that may read a test's errors: storing them, moving them over from the old
         * app, and turning them into guidance (what to repeat, hard words, decoys, level-ups).
         * A screen that needs them gets the guidance, never the errors.
         */
        val ERROR_READERS = setOf(
            "data/HistoryEntry.kt",
            "data/HistoryJson.kt",
            "data/HistoryStore.kt",
            "oldapp/OldStateConverter.kt",
            "oldapp/OldStateUpgrade.kt",
            "passages/PassageAbout.kt",
            "stats/DaySummary.kt",
            "stats/PassageTotals.kt",
            "stats/StatsRepeat.kt",
            "training/ErrorWords.kt",
            "training/FinishSummary.kt",
            "training/Level10Generator.kt",
            "training/PerfectRun.kt",
            "training/TestRecord.kt",
        )

        val DRAWING_IMPORTS = listOf(
            "import android.view",
            "import android.widget",
            "import com.calmted.biblebyheart.ui.kit",
            "import com.calmted.biblebyheart.ui.nav",
        )
    }
}
