package com.calmted.biblebyheart.translations

import com.calmted.biblebyheart.StringFiles
import org.junit.Assert.assertEquals
import org.junit.Test

class NoSourceLineTest {
    @Test
    fun noStringTellsWhereATranslationsTextComesFrom() {
        val sourceLines = StringFiles.all().filter { (_, text) -> text.contains("bible.com", ignoreCase = true) }
        assertEquals(emptyList<Pair<String, String>>(), sourceLines)
    }
}
