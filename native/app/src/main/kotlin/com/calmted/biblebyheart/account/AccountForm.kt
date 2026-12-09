package com.calmted.biblebyheart.account

import com.calmted.biblebyheart.feedback.Report

/**
 * The rules the account forms check before they send anything; the API checks them again.
 * Sign-in takes an email or a user name; a new account takes a user name and a password that
 * [isNewPassword].
 */
object AccountForm {
    private val USER_NAME = Regex("[A-Za-z][A-Za-z0-9]{2,}")
    private const val PASSWORD_MIN = 8
    private const val PASSWORD_MAX = 40
    private const val PASSWORD_SYMBOLS = "@.#\$!%*?&"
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

    /** A user name: a letter first, then letters and digits, three characters or more. */
    fun isUserName(text: String): Boolean = USER_NAME.matches(text)

    /** What sign-in takes: an email the API accepts, or a user name. */
    fun isIdentifier(text: String): Boolean = Report.isEmail(text) || isUserName(text)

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

    /** 8 to 40 characters, with a lowercase letter, an uppercase letter, a digit and one of [PASSWORD_SYMBOLS]. */
    fun isNewPassword(text: String): Boolean =
        text.length in PASSWORD_MIN..PASSWORD_MAX &&
            text.any { it.isLowerCase() } &&
            text.any { it.isUpperCase() } &&
            text.any { it.isDigit() } &&
            text.any { it in PASSWORD_SYMBOLS }
}
