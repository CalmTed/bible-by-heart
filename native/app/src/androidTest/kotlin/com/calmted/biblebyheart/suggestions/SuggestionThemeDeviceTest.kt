package com.calmted.biblebyheart.suggestions

import com.calmted.biblebyheart.DeviceTestRunner
import com.calmted.biblebyheart.data.BookNameLanguage
import org.junit.Assert.assertEquals
import org.junit.Test

/** Topic names come from the interface strings, in the language of the translation, whatever the phone's language. */
class SuggestionThemeDeviceTest {
    private val context get() = DeviceTestRunner.appContext

    @Test
    fun ukrainianTranslationNamesTopicsInUkrainianAndEnglishOnesInEnglish() {
        assertEquals("Відданість Богу", SuggestionTheme.DEVOTION.titleIn(context, BookNameLanguage.UKRAINIAN))
        assertEquals("Devotion", SuggestionTheme.DEVOTION.titleIn(context, BookNameLanguage.ENGLISH))
        assertEquals("Відданість Богу", SuggestionTheme.DEVOTION.titleIn(context, BookNameLanguage.RUSSIAN))
    }
}
