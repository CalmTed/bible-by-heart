package com.calmted.biblebyheart.sync

import com.calmted.biblebyheart.account.AccountResult

/** What the person answered when asked whether the phone syncs with the signed-in account. */
enum class SyncChoice(val code: String) {
    ON("on"),
    NOT_NOW("not-now"),
}

/** Why the last sync stopped, said in plain words on the settings row. */
enum class SyncProblem {
    /** The server could not be reached: no network, or the server is down. */
    OFFLINE,

    /** The server answered, but did not take the sync. */
    REFUSED,
    ;

    companion object {
        /** The problem [outcome] tells of; null when it went well, or nobody is signed in. */
        fun of(outcome: AccountResult<*>): SyncProblem? = when (outcome) {
            is AccountResult.Done -> null
            is AccountResult.Refused -> REFUSED
            is AccountResult.Unavailable -> if (outcome.reason == AccountResult.NOT_SIGNED_IN) null else OFFLINE
        }
    }
}

/** What came back when a sync stopped, for a report: the server's [status], null when none answered, and the [text] said. */
data class SyncDetail(val status: Int?, val text: String) {
    companion object {
        fun of(outcome: AccountResult<*>): SyncDetail? = when (outcome) {
            is AccountResult.Done -> null
            is AccountResult.Refused -> SyncDetail(outcome.status, outcome.message)
            is AccountResult.Unavailable -> SyncDetail(null, outcome.reason)
        }
    }
}

/** What a person can do about a sync that stopped. */
enum class SyncAdvice {
    /** Wait for a connection. */
    OFFLINE,

    /** Wait: the server is at fault. */
    SERVER,

    /** Wait: too many tries. */
    BUSY,
    SIGN_IN,

    /** The admin paused the account or its sync. */
    PAUSED,
    REPORT,
    ;

    companion object {
        /** The advice for a [problem] whose answer had [status]. */
        fun of(problem: SyncProblem, status: Int?): SyncAdvice = when {
            problem == SyncProblem.OFFLINE || status == null -> OFFLINE
            status >= 500 -> SERVER
            status == 429 -> BUSY
            status == 401 -> SIGN_IN
            status == 403 || status == 423 -> PAUSED
            else -> REPORT
        }
    }
}

/** What the settings row says of sync. */
enum class SyncLine { OFF, RUNNING, HISTORY_LEFT, OFFLINE, REFUSED, LAST, NEVER }

/**
 * Sync as the settings row shows it: the person's [choice], whether a sync runs now with how many
 * tests of the history are still to come ([historyLeft]), when it last went to the end, and why the
 * last one stopped, with what came back then ([detail]).
 */
data class SyncState(
    val choice: SyncChoice? = null,
    val running: Boolean = false,
    val historyLeft: Long? = null,
    val lastAt: Long? = null,
    val problem: SyncProblem? = null,
    val detail: SyncDetail? = null,
) {
    /** What to do about the last sync that stopped; null when it did not. */
    val advice: SyncAdvice? get() = problem?.let { SyncAdvice.of(it, detail?.status) }

    val agreed: Boolean get() = choice == SyncChoice.ON

    /**
     * Whether the account's history is still coming: agreed, and no sync went to the end yet, as the
     * first that does brings all of it. The stats say so until then.
     */
    val historyComing: Boolean get() = agreed && lastAt == null

    val line: SyncLine
        get() = when {
            !agreed -> SyncLine.OFF
            running && (historyLeft ?: 0) > 0 -> SyncLine.HISTORY_LEFT
            running -> SyncLine.RUNNING
            problem == SyncProblem.OFFLINE -> SyncLine.OFFLINE
            problem == SyncProblem.REFUSED -> SyncLine.REFUSED
            lastAt != null -> SyncLine.LAST
            else -> SyncLine.NEVER
        }
}
