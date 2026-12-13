package com.calmted.biblebyheart.account

import com.calmted.biblebyheart.R

/**
 * How a sign-in with Google ended, and the [notice] the form then shows; null when there is
 * nothing to say. None is a failure of the app: learning goes on without an account.
 */
enum class GoogleOutcome(val notice: Int?) {
    SIGNED_IN(null),

    /** The person closed Google's sheet. */
    CANCELLED(null),

    /** Google found no account on the phone. */
    NO_ACCOUNT(R.string.google_no_account),

    /** The phone has nothing that shows Google's sheet. */
    NOT_ON_PHONE(R.string.google_not_on_phone),

    /** Google's sheet gave no token. */
    NO_TOKEN(R.string.google_failed),

    /** The server did not take Google's token. */
    REFUSED(R.string.google_refused),

    /** The server has limited the tries. */
    LIMITED(R.string.sign_in_limited),

    /** The server did not answer. */
    NO_ANSWER(R.string.account_no_answer);

    companion object {
        /** How the server's part ended, once Google gave its token. */
        fun of(result: AccountResult<Unit>): GoogleOutcome = when (result) {
            is AccountResult.Done -> SIGNED_IN
            is AccountResult.Refused ->
                if (AccountForm.signInRefusal(result.status) == SignInRefusal.LIMITED) LIMITED else REFUSED
            is AccountResult.Unavailable -> NO_ANSWER
        }
    }
}
