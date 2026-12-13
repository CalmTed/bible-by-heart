package com.calmted.biblebyheart.account

import org.junit.Assert.assertEquals
import org.junit.Test

class AccountFormTest {
    @Test
    fun aUserNameNamesTheFirstRuleItBreaks() {
        assertEquals(null, AccountForm.userNameBreaks("Anna"))
        assertEquals(null, AccountForm.userNameBreaks("ann3"))
        assertEquals(AccountRule.USER_NAME_LENGTH, AccountForm.userNameBreaks("an"))
        assertEquals(AccountRule.USER_NAME_LETTER_FIRST, AccountForm.userNameBreaks("3ann"))
        assertEquals(AccountRule.USER_NAME_LETTER_FIRST, AccountForm.userNameBreaks("Ганна"))
        assertEquals(AccountRule.USER_NAME_LETTERS_DIGITS, AccountForm.userNameBreaks("ann a"))
        assertEquals(AccountRule.USER_NAME_LETTERS_DIGITS, AccountForm.userNameBreaks("ann_"))
        assertEquals(AccountRule.USER_NAME_LETTERS_DIGITS, AccountForm.userNameBreaks("annа"))
    }

    @Test
    fun anEmailIsTheOneTheApiAccepts() {
        assertEquals(null, AccountForm.emailBreaks("someone@example.com"))
        assertEquals(AccountRule.EMAIL, AccountForm.emailBreaks("someone@example"))
        assertEquals(AccountRule.EMAIL, AccountForm.emailBreaks("someone"))
    }

    @Test
    fun signInTakesAnEmailOrAUserName() {
        assertEquals(null, AccountForm.identifierBreaks("someone@example.com"))
        assertEquals(null, AccountForm.identifierBreaks("someone"))
        assertEquals(AccountRule.IDENTIFIER, AccountForm.identifierBreaks("some one@example"))
        assertEquals(AccountRule.IDENTIFIER, AccountForm.identifierBreaks("ab"))
        assertEquals(AccountRule.IDENTIFIER, AccountForm.identifierBreaks(""))
    }

    @Test
    fun aRefusedSignInNamesTheWaitOnlyWhenTheServerLimitedTheTries() {
        assertEquals(SignInRefusal.WRONG, AccountForm.signInRefusal(401))
        assertEquals(SignInRefusal.LIMITED, AccountForm.signInRefusal(429))
        assertEquals(SignInRefusal.CHECK_INPUT, AccountForm.signInRefusal(400))
        assertEquals(SignInRefusal.CHECK_INPUT, AccountForm.signInRefusal(500))
    }

    @Test
    fun aNewPasswordNamesTheFirstRuleItBreaks() {
        assertEquals(null, AccountForm.newPasswordBreaks("Secret1!"))
        assertEquals(null, AccountForm.newPasswordBreaks("Secret1;"))
        assertEquals(null, AccountForm.newPasswordBreaks("Secret1\\"))
        assertEquals(AccountRule.PASSWORD_LENGTH, AccountForm.newPasswordBreaks("Secret1"))
        assertEquals(AccountRule.PASSWORD_LOWERCASE, AccountForm.newPasswordBreaks("SECRET1!"))
        assertEquals(AccountRule.PASSWORD_UPPERCASE, AccountForm.newPasswordBreaks("secret1!"))
        assertEquals(AccountRule.PASSWORD_DIGIT, AccountForm.newPasswordBreaks("Secrets!"))
        assertEquals(AccountRule.PASSWORD_SYMBOL, AccountForm.newPasswordBreaks("Secret12"))
        assertEquals(AccountRule.PASSWORD_CHARACTERS, AccountForm.newPasswordBreaks("Secret 1!"))
        assertEquals(AccountRule.PASSWORD_CHARACTERS, AccountForm.newPasswordBreaks("Пароль1!Aa"))
    }

    @Test
    fun thePasswordTypedAgainIsTheSame() {
        assertEquals(null, AccountForm.passwordAgainBreaks("Secret1!", "Secret1!"))
        assertEquals(AccountRule.PASSWORDS_SAME, AccountForm.passwordAgainBreaks("Secret1!", "Secret1"))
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
    fun aNewPasswordHasEightToFortyCharacters() {
        assertEquals(AccountRule.PASSWORD_LENGTH, AccountForm.newPasswordBreaks("Sec1!"))
        assertEquals(null, AccountForm.newPasswordBreaks("Sec1!" + "a".repeat(35)))
        assertEquals(AccountRule.PASSWORD_LENGTH, AccountForm.newPasswordBreaks("Sec1!" + "a".repeat(36)))
    }
}
