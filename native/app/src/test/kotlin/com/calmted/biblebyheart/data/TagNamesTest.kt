package com.calmted.biblebyheart.data

import com.calmted.biblebyheart.passages.TagChoice
import com.calmted.biblebyheart.settings.SwipeTagAdd
import org.junit.Assert.assertEquals
import org.junit.Test

class TagNamesTest {
    private val madeInUkrainian = Tag("s", 0, name = "Обрані")
    private val madeInEnglish = Tag("s", 0, name = "Selected")
    private val own = Tag("o", 0, name = "Hope")

    @Test
    fun theBuiltInTagShowsInTheInterfaceLanguageWhicheverLanguageMadeIt() {
        assertEquals("Selected", TagNames.shown(madeInUkrainian, "Selected").name)
        assertEquals("Обрані", TagNames.shown(madeInEnglish, "Обрані").name)
        assertEquals("Обрані", TagNames.shown(madeInUkrainian, "Обрані").name)
    }

    @Test
    fun aTagThePersonNamedKeepsItsName() {
        assertEquals(listOf("Hope", "Selected"), TagNames.shown(listOf(own, madeInUkrainian), "Selected").map { it.name })
    }

    @Test
    fun theBuiltInNameTypedInEitherLanguageIsTheBuiltInTag() {
        assertEquals("Обрані", TagNames.typed("selected", "Обрані"))
        assertEquals("Selected", TagNames.typed("Обрані", "Selected"))
        assertEquals("Hope", TagNames.typed("Hope", "Selected"))
    }

    @Test
    fun typingTheBuiltInNameInTheOtherLanguageMakesNoSecondTag() {
        assertEquals(SwipeTagAdd.Made("s", null), SwipeTagAdd.made(listOf(madeInEnglish), "Обрані", "Обрані") { "new" })
        assertEquals(SwipeTagAdd.Made("s", null), SwipeTagAdd.made(listOf(madeInEnglish), "selected", "Обрані") { "new" })
    }

    @Test
    fun theTagChoiceOffersTheBuiltInTagByItsShownName() {
        val offered = TagChoice(chosenIds = listOf("s")).offered(TagNames.shown(listOf(madeInUkrainian), "Selected"))
        assertEquals(listOf("Selected"), offered.map { it.name })
    }
}
