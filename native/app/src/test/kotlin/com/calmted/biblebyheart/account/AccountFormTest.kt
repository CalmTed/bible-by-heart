package com.calmted.biblebyheart.account

import org.junit.Assert.assertEquals
import org.junit.Test

class AccountFormTest {
    @Test
    fun anEmailIsTheOneTheApiAccepts() {
        assertEquals(null, AccountForm.emailBreaks("someone@example.com"))
        assertEquals(AccountRule.EMAIL, AccountForm.emailBreaks("someone@example"))
        assertEquals(AccountRule.EMAIL, AccountForm.emailBreaks("someone"))
        assertEquals(AccountRule.EMAIL, AccountForm.emailBreaks(""))
    }

    @Test
    fun aCodeIsSixDigitsWithSpacesOrDashesBetweenThem() {
        assertEquals(null, AccountForm.codeBreaks("123456"))
        assertEquals(null, AccountForm.codeBreaks("123 456"))
        assertEquals(null, AccountForm.codeBreaks("123-456"))
        assertEquals(AccountRule.CODE, AccountForm.codeBreaks("12345"))
        assertEquals(AccountRule.CODE, AccountForm.codeBreaks("1234567"))
        assertEquals(AccountRule.CODE, AccountForm.codeBreaks("12a456"))
        assertEquals(AccountRule.CODE, AccountForm.codeBreaks("123456a"))
        assertEquals(AccountRule.CODE, AccountForm.codeBreaks("١٢٣٤٥٦"))
    }

    @Test
    fun theCodeSentIsItsDigitsOnly() {
        assertEquals("123456", AccountForm.code("123 456"))
        assertEquals("123456", AccountForm.code("123-456"))
        assertEquals("", AccountForm.code("  "))
    }

    @Test
    fun aRefusedCodeRequestSaysWhetherToWaitOrThatTheEmailWasNotSent() {
        assertEquals(CodeRefusal.WAIT, AccountForm.codeRequestRefusal(429))
        assertEquals(CodeRefusal.NOT_SENT, AccountForm.codeRequestRefusal(502))
        assertEquals(CodeRefusal.CHECK_INPUT, AccountForm.codeRequestRefusal(400))
        assertEquals(CodeRefusal.CHECK_INPUT, AccountForm.codeRequestRefusal(500))
    }

    @Test
    fun aRefusedCodeSignInNamesTheWaitOnlyWhenTheServerLimitedTheTries() {
        assertEquals(CodeRefusal.WRONG, AccountForm.codeSignInRefusal(401))
        assertEquals(CodeRefusal.WAIT, AccountForm.codeSignInRefusal(429))
        assertEquals(CodeRefusal.CHECK_INPUT, AccountForm.codeSignInRefusal(400))
        assertEquals(CodeRefusal.CHECK_INPUT, AccountForm.codeSignInRefusal(500))
    }
}
