package com.calmted.biblebyheart.account

import com.calmted.biblebyheart.feedback.Report

/**
 * The rules the sign-in forms check as each field is typed and again before they send anything;
 * the API checks them again. Each field has one function that names the rule its text breaks, or
 * null when the text holds it.
 */
object AccountForm {
    /** How many digits a sign-in code has. */
    const val CODE_LENGTH = 6

    private const val UNAUTHORIZED = 401
    private const val TOO_MANY_REQUESTS = 429
    private const val BAD_GATEWAY = 502

    /** An email the API accepts. */
    fun emailBreaks(text: String): AccountRule? = if (Report.isEmail(text)) null else AccountRule.EMAIL

    /** The digits of a sign-in code, read from what was typed or pasted: spaces and dashes between them are dropped. */
    fun code(typed: String): String = typed.filter { it in '0'..'9' }

    /** A sign-in code: six digits, nothing else but spaces and dashes between them. */
    fun codeBreaks(text: String): AccountRule? =
        if (text.all { it in '0'..'9' || it == ' ' || it == '-' } && code(text).length == CODE_LENGTH) null else AccountRule.CODE

    /**
     * What a refused request for a code is told: wait, when one was sent less than a minute ago or
     * the server limits the requests; the email could not be sent; or a check of what was typed.
     */
    fun codeRequestRefusal(status: Int): CodeRefusal = when {
        limited(status) -> CodeRefusal.WAIT
        status == BAD_GATEWAY -> CodeRefusal.NOT_SENT
        else -> CodeRefusal.CHECK_INPUT
    }

    /**
     * What a refused sign-in with a code is told: the code is wrong or has run out; a wait, once the
     * server has limited the tries; or a check of what was typed.
     */
    fun codeSignInRefusal(status: Int): CodeRefusal = when {
        status == UNAUTHORIZED -> CodeRefusal.WRONG
        limited(status) -> CodeRefusal.WAIT
        else -> CodeRefusal.CHECK_INPUT
    }

    /** The server has limited the tries of this phone or this email for a while. */
    fun limited(status: Int): Boolean = status == TOO_MANY_REQUESTS
}
