package com.calmted.biblebyheart.text

import com.calmted.biblebyheart.data.BookNameLanguage
import org.junit.Assert.assertEquals
import org.junit.Test

class TypeableTest {
    private val ukrainianAlphabet = "АБВГҐДЕЄЖЗИІЇЙКЛМНОПРСТУФХЦЧШЩЬЮЯ"
    private val russianAlphabet = "АБВГДЕЁЖЗИЙКЛМНОПРСТУФХЦЧШЩЪЫЬЭЮЯ"

    @Test
    fun everyUkrainianLetterInBothCasesIsTypeableInUkrainian() {
        assertEquals(33, ukrainianAlphabet.length)
        val text = ukrainianAlphabet + ukrainianAlphabet.lowercase()

        assertEquals(emptyList<String>(), Typeable.untypeable(text, BookNameLanguage.UKRAINIAN))
    }

    @Test
    fun everyRussianLetterInBothCasesIsTypeableInRussian() {
        assertEquals(33, russianAlphabet.length)
        val text = russianAlphabet + russianAlphabet.lowercase()

        assertEquals(emptyList<String>(), Typeable.untypeable(text, BookNameLanguage.RUSSIAN))
    }

    @Test
    fun russianOnlyLettersAreNotTypeableInUkrainian() {
        assertEquals(
            listOf("ъ", "ы", "э", "ё", "Ы"),
            Typeable.untypeable("ъыэёЫ", BookNameLanguage.UKRAINIAN),
        )
    }

    @Test
    fun ukrainianOnlyLettersAreNotTypeableInRussian() {
        assertEquals(listOf("є", "і", "ї", "ґ"), Typeable.untypeable("єіїґ", BookNameLanguage.RUSSIAN))
    }

    @Test
    fun aLatinLetterInCyrillicTextIsNotTypeable() {
        // a Latin c among Cyrillic letters, as a scanned text carries it
        assertEquals(listOf("c"), Typeable.untypeable("Бог cвіт", BookNameLanguage.UKRAINIAN))
    }

    @Test
    fun cyrillicIsNotTypeableInEnglish() {
        assertEquals(listOf("о"), Typeable.untypeable("God sо loved", BookNameLanguage.ENGLISH))
    }

    @Test
    fun digitsSpaceAndTheBasicPunctuationAreTypeableInEveryLanguage() {
        val shared = "0123456789 .,:;!?'\"-"

        for (language in BookNameLanguage.entries) {
            assertEquals(emptyList<String>(), Typeable.untypeable(shared, language))
        }
    }

    @Test
    fun typographyIsNotTypeableAndEachCharacterIsListedOnce() {
        val text = "Light—life… “Yes” — ‘no’ end"

        assertEquals(
            listOf("—", "…", "“", "”", "‘", "’", " "),
            Typeable.untypeable(text, BookNameLanguage.ENGLISH),
        )
    }

    @Test
    fun editorialMarksAndOtherAsciiAreNotTypeable() {
        assertEquals(listOf("[", "]", "(", "*", "_"), Typeable.untypeable("[and] (he* _", BookNameLanguage.ENGLISH))
    }

    @Test
    fun aCharacterOutsideTheBasicPlaneIsOneCharacter() {
        assertEquals(listOf("🙏"), Typeable.untypeable("Amen 🙏", BookNameLanguage.ENGLISH))
    }

    @Test
    fun aCharacterIsDescribedWithItsCodePoint() {
        assertEquals("\"—\" (U+2014)", Typeable.describe("—"))
        assertEquals("\" \" (U+00A0)", Typeable.describe(" "))
        assertEquals("\"🙏\" (U+1F64F)", Typeable.describe("🙏"))
    }
}
