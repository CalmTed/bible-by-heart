package com.calmted.biblebyheart.account

import org.junit.Assert.assertEquals
import org.junit.Test

class AccountFormTest {
    @Test
    fun userNameStartsWithALetterAndHasThreeOrMoreLettersAndDigits() {
        assertEquals(true, AccountForm.isUserName("Anna"))
        assertEquals(true, AccountForm.isUserName("ann3"))
        assertEquals(false, AccountForm.isUserName("an"))
        assertEquals(false, AccountForm.isUserName("3ann"))
        assertEquals(false, AccountForm.isUserName("ann a"))
        assertEquals(false, AccountForm.isUserName("ann_"))
    }

    @Test
    fun signInTakesAnEmailOrAUserName() {
        assertEquals(true, AccountForm.isIdentifier("someone@example.com"))
        assertEquals(true, AccountForm.isIdentifier("someone"))
        assertEquals(false, AccountForm.isIdentifier("some one@example"))
        assertEquals(false, AccountForm.isIdentifier("ab"))
        assertEquals(false, AccountForm.isIdentifier(""))
    }

    @Test
    fun aRefusedSignInNamesTheWaitOnlyWhenTheServerLimitedTheTries() {
        assertEquals(SignInRefusal.WRONG, AccountForm.signInRefusal(401))
        assertEquals(SignInRefusal.LIMITED, AccountForm.signInRefusal(429))
        assertEquals(SignInRefusal.CHECK_INPUT, AccountForm.signInRefusal(400))
        assertEquals(SignInRefusal.CHECK_INPUT, AccountForm.signInRefusal(500))
    }

    @Test
    fun newPasswordNeedsEveryKindOfCharacter() {
        assertEquals(true, AccountForm.isNewPassword("Secret1!"))
        assertEquals(false, AccountForm.isNewPassword("Secret1"))
        assertEquals(false, AccountForm.isNewPassword("secret1!"))
        assertEquals(false, AccountForm.isNewPassword("SECRET1!"))
        assertEquals(false, AccountForm.isNewPassword("Secrets!"))
        assertEquals(false, AccountForm.isNewPassword("Secret1;"))
    }

    @Test
    fun aResetCodeIsTakenFromTheCodeOrFromTheWholeLink() {
        assertEquals("abc.def-ghi_jkl", AccountForm.resetCode("  abc.def-ghi_jkl "))
        assertEquals("abc.def", AccountForm.resetCode("https://biblebyheart.app/api/user/requestPaswordResetForm?code=abc.def"))
        assertEquals("abc.def", AccountForm.resetCode("https://x.app/form?code=abc.def&lang=en"))
        assertEquals("", AccountForm.resetCode("   "))
    }

    @Test
    fun aResetLinkOpensOnlyItsOwnPathWithACode() {
        assertEquals("abc.def", AccountForm.resetLinkCode("/api/user/requestPaswordResetForm", "abc.def"))
        assertEquals("abc.def", AccountForm.resetLinkCode("/api/user/requestPaswordResetForm", " abc.def "))
        assertEquals(null, AccountForm.resetLinkCode("/api/user/requestPaswordResetForm", null))
        assertEquals(null, AccountForm.resetLinkCode("/api/user/requestPaswordResetForm", "  "))
        assertEquals(null, AccountForm.resetLinkCode("/api/user/getAll", "abc.def"))
        assertEquals(null, AccountForm.resetLinkCode(null, "abc.def"))
    }

    @Test
    fun newPasswordHasEightToFortyCharacters() {
        assertEquals(false, AccountForm.isNewPassword("Sec1!"))
        assertEquals(true, AccountForm.isNewPassword("Sec1!" + "a".repeat(35)))
        assertEquals(false, AccountForm.isNewPassword("Sec1!" + "a".repeat(36)))
    }
}
