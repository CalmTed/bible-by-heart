package com.calmted.biblebyheart.suggestions

import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.ui.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Test

class SuggestionThemeTest {
    @Test
    fun topicNamesAreEnglishForEnglishBooks() {
        assertEquals(AppLanguage.ENGLISH, SuggestionTheme.nameLanguage(BookNameLanguage.ENGLISH))
    }

    @Test
    fun topicNamesAreUkrainianForUkrainianBooks() {
        assertEquals(AppLanguage.UKRAINIAN, SuggestionTheme.nameLanguage(BookNameLanguage.UKRAINIAN))
    }

    @Test
    fun topicNamesAreUkrainianForRussianBooksBecauseThereIsNoRussianInterface() {
        assertEquals(AppLanguage.UKRAINIAN, SuggestionTheme.nameLanguage(BookNameLanguage.RUSSIAN))
    }
}
