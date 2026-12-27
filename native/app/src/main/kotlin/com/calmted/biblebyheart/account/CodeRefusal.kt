package com.calmted.biblebyheart.account

import com.calmted.biblebyheart.R

/** How a code request or a sign-in with a code was refused, and the [notice] the form shows; see [AccountForm]. */
enum class CodeRefusal(val notice: Int) {
    /** The code is wrong, used or has run out. */
    WRONG(R.string.sign_in_code_wrong),

    /** A code went out a moment ago, or the server has limited the tries. */
    WAIT(R.string.sign_in_wait),

    /** The server could not send the email. */
    NOT_SENT(R.string.sign_in_not_sent),

    /** The server did not take what was typed. */
    CHECK_INPUT(R.string.account_check_input),
}
