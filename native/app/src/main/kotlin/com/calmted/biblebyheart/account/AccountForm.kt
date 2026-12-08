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

    /** A user name: a letter first, then letters and digits, three characters or more. */
    fun isUserName(text: String): Boolean = USER_NAME.matches(text)

    /** What sign-in takes: an email the API accepts, or a user name. */
    fun isIdentifier(text: String): Boolean = Report.isEmail(text) || isUserName(text)

    /** 8 to 40 characters, with a lowercase letter, an uppercase letter, a digit and one of [PASSWORD_SYMBOLS]. */
    fun isNewPassword(text: String): Boolean =
        text.length in PASSWORD_MIN..PASSWORD_MAX &&
            text.any { it.isLowerCase() } &&
            text.any { it.isUpperCase() } &&
            text.any { it.isDigit() } &&
            text.any { it in PASSWORD_SYMBOLS }
}
