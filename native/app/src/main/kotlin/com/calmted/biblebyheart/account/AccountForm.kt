package com.calmted.biblebyheart.account

import com.calmted.biblebyheart.feedback.Report

/**
 * The rules the account forms check as each field is typed and again before they send anything;
 * the API checks the user name, the email and the password's length again. Each field has one
 * function that names the first rule its text breaks, or null when the text holds them all.
 */
object AccountForm {
    private const val USER_NAME_MIN = 3
    private const val PASSWORD_MIN = 8
    private const val PASSWORD_MAX = 40
    private const val PASSWORD_SYMBOLS = "@'.,:;~#\$!%*?-+{}[]\\/<>&"
    private const val CODE_PARAMETER = "code="
    private const val RESET_LINK_PATH = "/api/user/requestPaswordResetForm"
    private const val UNAUTHORIZED = 401
    private const val TOO_MANY_REQUESTS = 429

    /**
     * The code of a reset link the app was opened with: the link's path and its `code` parameter.
     * Null for any other path, or when there is no code.
     */
    fun resetLinkCode(path: String?, code: String?): String? =
        code?.trim()?.takeIf { path == RESET_LINK_PATH && it.isNotEmpty() }

    /** A user name: a Latin letter first, then Latin letters and digits, three characters or more. */
    fun userNameBreaks(text: String): AccountRule? = when {
        text.firstOrNull()?.let(::isLatinLetter) != true -> AccountRule.USER_NAME_LETTER_FIRST
        !text.all { isLatinLetter(it) || it in '0'..'9' } -> AccountRule.USER_NAME_LETTERS_DIGITS
        text.length < USER_NAME_MIN -> AccountRule.USER_NAME_LENGTH
        else -> null
    }

    /** An email the API accepts. */
    fun emailBreaks(text: String): AccountRule? = if (Report.isEmail(text)) null else AccountRule.EMAIL

    /** What sign-in takes: an email the API accepts, or a user name. */
    fun identifierBreaks(text: String): AccountRule? =
        if (Report.isEmail(text) || userNameBreaks(text) == null) null else AccountRule.IDENTIFIER

    /**
     * A new password: 8 to 40 Latin letters, digits and [PASSWORD_SYMBOLS], with a lowercase
     * letter, an uppercase letter, a digit and a symbol.
     */
    fun newPasswordBreaks(text: String): AccountRule? = when {
        !text.all { isLatinLetter(it) || it in '0'..'9' || it in PASSWORD_SYMBOLS } -> AccountRule.PASSWORD_CHARACTERS
        text.length !in PASSWORD_MIN..PASSWORD_MAX -> AccountRule.PASSWORD_LENGTH
        text.none { it in 'a'..'z' } -> AccountRule.PASSWORD_LOWERCASE
        text.none { it in 'A'..'Z' } -> AccountRule.PASSWORD_UPPERCASE
        text.none { it in '0'..'9' } -> AccountRule.PASSWORD_DIGIT
        text.none { it in PASSWORD_SYMBOLS } -> AccountRule.PASSWORD_SYMBOL
        else -> null
    }

    /** The password typed again is the same as the first. */
    fun passwordAgainBreaks(password: String, again: String): AccountRule? =
        if (password == again) null else AccountRule.PASSWORDS_SAME

    /**
     * The code a reset needs, read from what the person pasted: the code itself, or the whole
     * link from the email, where the code is the value of its `code` parameter.
     */
    fun resetCode(pasted: String): String {
        val text = pasted.trim()
        val start = text.indexOf(CODE_PARAMETER)
        if (start < 0) return text
        return text.substring(start + CODE_PARAMETER.length).takeWhile { it != '&' && !it.isWhitespace() }
    }

    /**
     * What a refused sign-in is told: a wrong email, user name or password; a wait, only once the
     * server has limited the tries; or a check of what was typed.
     */
    fun signInRefusal(status: Int): SignInRefusal = when (status) {
        UNAUTHORIZED -> SignInRefusal.WRONG
        TOO_MANY_REQUESTS -> SignInRefusal.LIMITED
        else -> SignInRefusal.CHECK_INPUT
    }

    private fun isLatinLetter(c: Char): Boolean = c in 'a'..'z' || c in 'A'..'Z'
}
