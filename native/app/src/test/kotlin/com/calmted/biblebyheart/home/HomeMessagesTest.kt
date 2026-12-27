package com.calmted.biblebyheart.home

import com.calmted.biblebyheart.ui.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeMessagesTest {
    private fun message(id: String, start: Long, end: Long, en: String = "Hello $id", uk: String = "Привіт $id") =
        HomeMessage(id, HomeMessageKind.NEWS, start, end, en, uk)

    private fun shownIds(messages: List<HomeMessage>, now: Long, closed: Set<String> = emptySet()) =
        HomeMessages.shown(messages, closed, now, AppLanguage.ENGLISH).map { it.id }

    @Test
    fun showsAMessageFromItsStartUntilItsEndOnly() {
        val messages = listOf(message("a", 100, 200))
        assertEquals(emptyList<String>(), shownIds(messages, 99))
        assertEquals(listOf("a"), shownIds(messages, 100))
        assertEquals(listOf("a"), shownIds(messages, 199))
        assertEquals(emptyList<String>(), shownIds(messages, 200))
    }

    @Test
    fun aClosedMessageStaysClosed() {
        val messages = listOf(message("a", 0, 1000), message("b", 0, 1000))
        assertEquals(listOf("b"), shownIds(messages, 10, closed = setOf("a")))
    }

    @Test
    fun theEarliestStartComesFirst() {
        val messages = listOf(message("late", 50, 1000), message("early", 10, 1000))
        assertEquals(listOf("early", "late"), shownIds(messages, 60))
    }

    @Test
    fun aMessageMissingInTheInterfaceLanguageShowsTheOther() {
        val onlyUkrainian = listOf(message("a", 0, 10, en = "", uk = "Лише українською"))
        val onlyEnglish = listOf(message("b", 0, 10, en = "Only English", uk = " "))
        assertEquals("Лише українською", HomeMessages.shown(onlyUkrainian, emptySet(), 5, AppLanguage.ENGLISH).single().text)
        assertEquals("Only English", HomeMessages.shown(onlyEnglish, emptySet(), 5, AppLanguage.UKRAINIAN).single().text)
        assertEquals(
            "Привіт c",
            HomeMessages.shown(listOf(message("c", 0, 10)), emptySet(), 5, AppLanguage.UKRAINIAN).single().text,
        )
    }

    @Test
    fun aMessageEmptyInBothLanguagesIsNotShown() {
        assertEquals(emptyList<String>(), shownIds(listOf(message("a", 0, 10, en = " ", uk = "")), 5))
    }

    @Test
    fun looksAgainAtTheNextStartOrEnd() {
        val kept = KeptMessages(listOf(message("a", 100, 200), message("b", 150, 300)), emptySet())
        assertEquals(100L, kept.nextChange(0))
        assertEquals(150L, kept.nextChange(100))
        assertEquals(200L, kept.nextChange(150))
        assertEquals(300L, kept.nextChange(200))
        assertNull(kept.nextChange(300))
    }

    @Test
    fun readsTheServedAnswerKeepingAKindToComeAsNews() {
        val read = HomeMessages.read(
            """{"messages":[{"id":"x","kind":"party","start":1,"end":2,"en":"Hi","uk":"","more":true}]}""",
        )
        assertEquals(listOf(HomeMessage("x", HomeMessageKind.NEWS, 1, 2, "Hi", "")), read)
    }

    @Test
    fun forgetsTheClosedIdsNoLongerServed() {
        val served = listOf(message("a", 0, 10))
        assertEquals(setOf("a"), HomeMessages.stillClosed(setOf("a", "gone"), served))
    }

    @Test
    fun closedIdsGoThereAndBack() {
        val ids = setOf("b", "a")
        assertEquals(ids, HomeMessages.readIds(HomeMessages.writeIds(ids)))
    }
}
