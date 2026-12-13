package com.calmted.biblebyheart

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** In Ukrainian a tag is a «категорія» on every screen, never a «тег» or a «мітка». */
class UkrainianTagWordTest {
    @Test
    fun noUkrainianStringCallsATagOtherThanCategory() {
        val texts = StringFiles.texts(StringFiles.FILES.last().readText())
        assertTrue("the Ukrainian strings were not found", texts.size > 500)
        assertEquals(emptyList<Pair<String, String>>(), texts.filter { namesTagOtherwise(it.second) })
    }

    @Test
    fun theOtherWordsForATagAreCaught() {
        listOf("Теги", "Без тегу", "Включає цей тег", "Твої вірші, мітки й тренування", "Теґ")
            .forEach { assertTrue(it, namesTagOtherwise(it)) }
        listOf("Категорії", "Без категорії", "Стратегія", "Додати уривок до категорії")
            .forEach { assertTrue(it, !namesTagOtherwise(it)) }
    }

    private fun namesTagOtherwise(text: String) = OTHER_WORDS.containsMatchIn(text.lowercase())

    private companion object {
        val OTHER_WORDS = Regex("""(?<!\p{L})(тег|теґ|мітк)""")
    }
}
