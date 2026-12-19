package com.calmted.biblebyheart.account

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AccountNameTest {
    @Test
    fun halfOfTheEmailsNameIsHiddenAndNeverMoreThanFourLettersShow() {
        assertEquals("asa*@asd.asd", AccountName.hiddenEmail("asadov@asd.asd"))
        assertEquals("asad*@asd.asd", AccountName.hiddenEmail("asadovych@asd.asd"))
        assertEquals("anna*@gmail.com", AccountName.hiddenEmail("anna.maria.koval@gmail.com"))
    }

    @Test
    fun aShortEmailNameIsNeverShownWhole() {
        assertEquals("a*@b.c", AccountName.hiddenEmail("ab@b.c"))
        assertEquals("*@b.c", AccountName.hiddenEmail("a@b.c"))
        assertEquals("*@b.c", AccountName.hiddenEmail("@b.c"))
        assertEquals("rea*", AccountName.hiddenEmail("reader"))
        assertEquals("", AccountName.hiddenEmail(""))
    }

    @Test
    fun aLongDomainLosesItsMiddle() {
        assertEquals("a*@a-very-long….example.org", AccountName.hiddenEmail("abc@a-very-long-domain-of-a-school.example.org"))
    }

    @Test
    fun aNameHasThreeToFiftyCharactersWithoutTheSpacesAroundIt() {
        assertEquals("Оля", AccountName.clean("  Оля "))
        assertEquals("a".repeat(50), AccountName.clean("a".repeat(50)))
        listOf("", "    ", " ab ", "a".repeat(51), "Anna\nB").forEach { assertNull(AccountName.clean(it)) }
    }

    @Test
    fun anAccountWithoutANameIsNamedByItsHiddenEmailAndOneWithNeitherByNothing() {
        assertEquals("Anna", AccountSummary("Anna", "a@b.c").shownName)
        assertEquals("rea*@b.c", AccountSummary("", "reader@b.c").shownName)
        assertEquals("R", AccountSummary("", "reader@b.c").initial)
        assertNull(AccountSummary("", "").shownName)
        assertEquals("", AccountSummary("", "").initial)
    }
}
