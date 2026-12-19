package com.calmted.biblebyheart.suggestions

import com.calmted.biblebyheart.data.BookNameLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SuggestionOrderTest {
    private val shipped: Suggestions by lazy {
        Suggestions.read(File("src/main/assets/${Suggestions.ASSET}").readText())
    }

    @Test
    fun beforeAnyChoiceTheOrderIsThePopularityInTheLanguage() {
        val order = SuggestionOrder(shipped, BookNameLanguage.UKRAINIAN, "ukr-turk").after(emptyList())
        val popular = shipped.popular(BookNameLanguage.UKRAINIAN)
        assertEquals(popular.filter { it.addressIn("ukr-turk") != null }, order)
        assertEquals("psalm-23", order.first().id)
    }

    @Test
    fun aPassageTheTranslationLacksIsNeverOffered() {
        val turkoniak = SuggestionOrder(shipped, BookNameLanguage.UKRAINIAN, "ukr-turk").after(emptyList())
        assertFalse(turkoniak.any { it.id == "lamentations-3-22-23" })
        val synodal = SuggestionOrder(shipped, BookNameLanguage.RUSSIAN, "rus-syn").after(emptyList())
        assertTrue(synodal.any { it.id == "lamentations-3-22-23" })
    }

    @Test
    fun englishReadersGetThePopularityAmongEnglishReaders() {
        val english = SuggestionOrder(shipped, BookNameLanguage.ENGLISH, "eng-kjv").after(emptyList())
        assertEquals(shipped.popular(BookNameLanguage.ENGLISH), english)
    }

    @Test
    fun chosenPassagesAreLeftOut() {
        val order = SuggestionOrder(shipped, BookNameLanguage.ENGLISH, "esv")
        val chosen = order.after(emptyList()).take(3)
        val next = order.after(chosen)
        assertEquals(shipped.popular(BookNameLanguage.ENGLISH).size - 3, next.size)
        assertTrue(next.none { it in chosen })
    }

    @Test
    fun aChoiceLiftsWhatIsLearnedWithItFirstAndItsThemeALittle() {
        // p0 and p9 are about loving others, the rest about fear; p6 is learned with p0.
        val set = dataset(themes = listOf("others") + List(8) { "fear" } + "others", links = listOf(0 to 6))
        val order = SuggestionOrder(set, BookNameLanguage.ENGLISH, "esv").after(listOf(set.passages[0]))
        assertEquals(listOf(6, 1, 2, 3, 4, 5, 9, 7, 8), order.map { set.passages.indexOf(it) })
    }

    @Test
    fun aPassageLearnedWithSeveralChoicesComesAheadOfOneLearnedWithOne() {
        val set = dataset(themes = List(10) { "fear" }, links = listOf(0 to 5, 0 to 8, 1 to 8))
        val order = SuggestionOrder(set, BookNameLanguage.ENGLISH, "esv").after(set.passages.take(2))
        assertEquals(listOf(8, 5, 2, 3, 4, 6, 7, 9), order.map { set.passages.indexOf(it) })
    }

    @Test
    fun aThemeChosenAgainAndAgainComesForwardStepByStep() {
        // p0 to p3 and p9 are about heaven, the rest about wisdom.
        val set = dataset(themes = List(4) { "heaven" } + List(5) { "wisdom" } + "heaven", links = emptyList())
        val order = SuggestionOrder(set, BookNameLanguage.ENGLISH, "esv")
        fun placeOfP9(chosen: Int) = order.after(set.passages.take(chosen)).indexOfFirst { it == set.passages[9] }
        assertEquals(9, placeOfP9(0))
        assertEquals(6, placeOfP9(1))
        assertEquals(2, placeOfP9(2))
        assertEquals(1, placeOfP9(3))
    }

    @Test
    fun aThemeChosenManyTimesNeverLiftsAPassagePastOneLearnedWithAChoice() {
        // p0 to p4 are about heaven, the rest about wisdom; p9, the least popular, is learned with p3.
        val set = dataset(themes = List(5) { "heaven" } + List(5) { "wisdom" }, links = listOf(3 to 9))
        val order = SuggestionOrder(set, BookNameLanguage.ENGLISH, "esv").after(set.passages.take(4))
        assertEquals(listOf(9, 4, 5, 6, 7, 8), order.map { set.passages.indexOf(it) })
    }

    @Test
    fun aThemeLiftsAPassageByAtMostTwoChoicesWorth() {
        // p0 to p2 and p9 are about heaven, the rest about wisdom; two heaven choices bring p9 level with p3.
        val set = dataset(themes = List(3) { "heaven" } + List(6) { "wisdom" } + "heaven", links = emptyList())
        val order = SuggestionOrder(set, BookNameLanguage.ENGLISH, "esv")
        fun ranked(chosen: Int) = order.after(set.passages.take(chosen)).map { set.passages.indexOf(it) }
        assertEquals(listOf(2, 3, 9, 4, 5, 6, 7, 8), ranked(2))
        assertEquals(listOf(3, 9, 4, 5, 6, 7, 8), ranked(3))
    }

    @Test
    fun aPassageChosenTwiceCountsOnce() {
        // p8 is learned with p0, p2 with p1; counted twice, p0's link would put p8 ahead of p2.
        val set = dataset(themes = List(10) { "fear" }, links = listOf(0 to 8, 1 to 2))
        val (p0, p1) = set.passages
        val order = SuggestionOrder(set, BookNameLanguage.ENGLISH, "esv")
        assertEquals(order.after(listOf(p0, p1)), order.after(listOf(p0, p0, p1)))
        assertEquals("p2", order.after(listOf(p0, p0, p1)).first().id)
    }

    /** Ten passages, p0 to p9, most popular first, of [themes], learned together as [links] say. */
    private fun dataset(themes: List<String>, links: List<Pair<Int, Int>>): Suggestions {
        val rows = themes.mapIndexed { i, theme ->
            val with = links.filter { it.first == i }.joinToString(",") { "\"p${it.second}\"" }
            """{"id": "p$i", "theme": "$theme", "address": "John 1:${i + 1}", "with": [$with]}"""
        }
        val ids = themes.indices.joinToString(",") { "\"p$it\"" }
        val topics = themes.distinct().joinToString(",") { """{"code": "$it", "en": "$it", "uk": "$it"}""" }
        return Suggestions.read("""{"topics": [$topics], "passages": [${rows.joinToString(",")}], "popular": {"en": [$ids]}}""")
    }
}
