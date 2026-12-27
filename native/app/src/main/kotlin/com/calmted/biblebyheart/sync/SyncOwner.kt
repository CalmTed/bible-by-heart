package com.calmted.biblebyheart.sync

import com.calmted.biblebyheart.data.Storage

/**
 * The phone holds records last synced with another account than the one signed in: [unsynced] of
 * its passages, tags, train modes and tests were changed or made after that and never reached it.
 */
data class OtherAccount(val unsynced: Int)

/**
 * What the question before a first sync has to say of the phone it is asked on: the [other] account
 * whose records it holds, and whether the history removed from it comes back ([historyReturns]).
 */
data class SyncQuestion(val other: OtherAccount? = null, val historyReturns: Boolean = false)

/** What the question before the first sync answers of [OtherAccount]'s records. */
enum class OtherRecords {
    /** The same person: they join this account. */
    ADD,

    /** Someone else: they leave this phone, kept in a silent copy first, and stay in the other account. */
    REMOVE,
}

/** Whose records the phone holds: asked before anything is sent to an account. */
object SyncOwner {
    /** Why a sync stopped before sending anything: the phone holds [other] records. */
    const val OTHER_ACCOUNT = "another account's records"

    /**
     * The other account the phone's records were synced with, when no log of the phone's belongs to
     * [account]; null when they are this account's, were never synced, or are only what every phone
     * makes by itself ([holdsNothing]). A log already synced with
     * [account] means the person chose, so a run stopped between the two logs never asks again.
     * [account] is the server's id of it, never empty.
     */
    fun other(parts: Storage.Parts, account: String): OtherAccount? {
        require(account.isNotEmpty()) { "an account without its id" }
        val accounts = parts.sync.accounts()
        if (accounts.isEmpty() || account in accounts.values || holdsNothing(parts)) return null
        val unsynced = accounts.entries.sumOf { (log, owner) ->
            val copies = parts.sync.read(log, owner)
            copies.toSend(SyncStoredPhone.records(parts, copies)).count { it.part != SyncPart.SETTINGS }
        }
        return OtherAccount(unsynced)
    }

    /** What the question says on this phone to the person signed in to [account]; see [other]. */
    fun question(parts: Storage.Parts, account: String): SyncQuestion {
        val accounts = parts.sync.accounts()
        val historyReturns = accounts[SyncLog.RECORDS] == account && SyncLog.HISTORY !in accounts
        return SyncQuestion(other(parts, account), historyReturns)
    }

    /** Whether the phone holds no passage, test, tag or train mode of a person's, deleted ones included: only «Selected» and the built-in mode. */
    private fun holdsNothing(parts: Storage.Parts): Boolean {
        val swipeTag = parts.settings.read().swipeTagId
        return parts.passages.allWithDeleted().isEmpty() && parts.history.ids().isEmpty() &&
            parts.tags.allWithDeleted().all { it.id == swipeTag } && parts.trainModes.allWithDeleted().all { it.builtIn }
    }
}
