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
    fun typographyFoldsIntoItsTypeableTwins() {
        assertEquals(
            "Light-life... \"Yes\" - 'no' end",
            Typeable.fold("Light—life… “Yes” — ‘no’ end"),
        )
    }

    @Test
    fun theUkrainianApostropheAndGuillemetsFoldIntoTypeableOnes() {
        val folded = Typeable.fold("«Обʼєднані» сім’ї й сім`ї")

        assertEquals("\"Об'єднані\" сім'ї й сім'ї", folded)
    }

    @Test
    fun invisibleSpacesAndLineBreaksFoldIntoTheSpace() {
        assertEquals("God so  loved the world", Typeable.fold("God\u00A0so\n\tloved\u202Fthe\u2009world"))
    }

    @Test
    fun foldedTypographyIsTypeableInEveryLanguage() {
        val typography = "—–‑−―“”„«»‘’‚`´′″… \u00A0\u202F\u2009\u2007\t\n\r"

        for (language in BookNameLanguage.entries) {
            assertEquals(emptyList<String>(), Typeable.untypeable(Typeable.fold(typography), language))
        }
    }

    @Test
    fun foldLeavesTypeableTextAndOtherCharactersAlone() {
        val text = "Бог любить світ. [and] ★ 🙏 c"

        assertEquals(text, Typeable.fold(text))
        assertEquals(null, Typeable.twin('['))
        assertEquals("-", Typeable.twin('—'))
    }

    @Test
    fun textOfUnknownLanguageIsCheckedInTheLanguageThatTypesMostOfIt() {
        val all = listOf(BookNameLanguage.UKRAINIAN) + BookNameLanguage.entries

        assertEquals(listOf("★"), Typeable.untypeableInAny("For God so loved ★", all))
        assertEquals(listOf("ы"), Typeable.untypeableInAny("Бог любить світ ы", all))
        // a tie keeps the first language
        assertEquals(listOf("★"), Typeable.untypeableInAny("★", all))
        assertEquals(listOf("ы", "э"), Typeable.untypeableInAny("ыэ і", listOf(BookNameLanguage.UKRAINIAN, BookNameLanguage.ENGLISH)))
    }

    @Test
    fun aCharacterIsShownItselfUnlessItDrawsNothing() {
        assertEquals("★", Typeable.shown("★"))
        assertEquals("🙏", Typeable.shown("🙏"))
        assertEquals("U+200B", Typeable.shown("\u200B"))
        assertEquals("U+0009", Typeable.shown("\t"))
        assertEquals("U+2003", Typeable.shown("\u2003"))
    }

    @Test
    fun aCharacterIsDescribedWithItsCodePoint() {
        assertEquals("\"—\" (U+2014)", Typeable.describe("—"))
        assertEquals("\" \" (U+00A0)", Typeable.describe(" "))
        assertEquals("\"🙏\" (U+1F64F)", Typeable.describe("🙏"))
    }
}
