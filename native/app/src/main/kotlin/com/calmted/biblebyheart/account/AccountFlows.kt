package com.calmted.biblebyheart.account

import com.calmted.biblebyheart.api.ApiClient
import com.calmted.biblebyheart.api.LoginResponse
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.sync.SyncAsk
import com.calmted.biblebyheart.sync.SyncOwner
import com.calmted.biblebyheart.sync.SyncRun
import com.calmted.biblebyheart.sync.SyncStoredPhone
import com.calmted.biblebyheart.data.TaskExecutor
import com.calmted.biblebyheart.ui.AppLanguage

/**
 * The account calls as the screens make them. The call runs on [executor] and its answer reaches
 * [onResult] on the main thread. A sign-in keeps its session in [storage] before it reports Done,
 * so Done always means the session is on the phone. Every change of the session kept here is told
 * through [news] before the call reports back, so each place that shows the account shows it as it is.
 */
class AccountFlows(
    private val api: ApiClient,
    private val executor: TaskExecutor,
    private val storage: Storage,
    private val news: AccountNews,
) {
    /** Asks for a sign-in code to be sent to [email], written in [language]. */
    fun requestEmailCode(email: String, language: AppLanguage?, onResult: (AccountResult<Unit>) -> Unit) {
        executor.run({ AccountClient(api) { }.requestEmailCode(email, language) }) { onResult(it.orNotRun()) }
    }

    /** Signs in with the [code] sent to [email], making the account, with mails in [language], when there is none. */
    fun logInWithEmailCode(email: String, code: String, language: AppLanguage?, onResult: (AccountResult<Unit>) -> Unit) =
        signIn(onResult, email) { it.logInWithEmailCode(email, code, language) }

    /** Signs in with the [idToken] Google made for this app, making the account, with mails in [language], when there is none. */
    fun logInWithGoogle(idToken: String, language: AppLanguage?, onResult: (AccountResult<Unit>) -> Unit) =
        signIn(onResult) { it.logInWithGoogle(idToken, language) }

    /** Runs the sign-in [call] and keeps its session with the account's name and email, or with [knownEmail] when they do not come. */
    private fun signIn(
        onResult: (AccountResult<Unit>) -> Unit, knownEmail: String = "", call: (AccountClient) -> AccountResult<LoginResponse>,
    ) {
        var answered: Session? = null
        executor.run({
            val client = AccountClient(api) { answered = it }
            val outcome = call(client)
            val session = answered
            if (outcome is AccountResult.Done && session != null) {
                // The id, name and email are kept with the tokens, so the screens and the question before
                // the first sync know them without a call.
                val known = (client.userInfo(session.accessToken) as? AccountResult.Done)?.value ?: AccountInfo("", AccountSummary("", knownEmail))
                answered = session.with(known)
            }
            outcome.asUnit()
        }) { result ->
            val outcome = result.orNotRun()
            val session = answered
            when {
                outcome !is AccountResult.Done -> onResult(outcome)
                session == null -> onResult(AccountResult.Unavailable("no session came back"))
                else -> change({ it.save(session) }) { kept ->
                    onResult(if (kept) AccountResult.Done(Unit) else AccountResult.Unavailable("session not kept"))
                }
            }
        }
    }

    /**
     * Ends the session on this phone and, when the server can be reached, on the server. The phone
     * forgets the tokens either way.
     */
    fun logOut(onResult: (AccountResult<Unit>) -> Unit) = loaded { session ->
        if (session == null) {
            onResult(AccountResult.Done(Unit))
            return@loaded
        }
        executor.run({ AccountClient(api) { }.logOut(session.accessToken) }) {
            change({ it.clear() }) { onResult(AccountResult.Done(Unit)) }
        }
    }

    /** Gives the signed-in account the name [name], one [AccountName.clean] made; the old name stays when the server does not take it. */
    fun rename(name: String, onResult: (AccountResult<Unit>) -> Unit) =
        signedInCall({ client, token -> client.rename(token, name) }, onResult) { session ->
            change({ it.replace(session, session.copy(userName = name)) }) { onResult(AccountResult.Done(Unit)) }
        }

    /**
     * Removes the signed-in account from the server and signs the phone out. With [wipePhone] the
     * phone's own data is replaced by an empty state as well, and that is not undone.
     */
    fun deleteAccount(wipePhone: Boolean, onResult: (AccountResult<Unit>) -> Unit) =
        signedInCall({ client, token -> client.remove(token) }, onResult) {
            change({ it.clear() }) { finishDelete(wipePhone, onResult) }
        }

    /**
     * Starts this phone again from nothing: signed in, the account is removed from the server
     * first, as [deleteAccount] with the phone's data, and nothing changes when that is refused;
     * signed out, only the phone's data goes.
     */
    fun resetAll(onResult: (AccountResult<Unit>) -> Unit) {
        storage.run({ SessionStore(it.device).load() }) { loaded ->
            when {
                loaded.isFailure -> onResult(AccountResult.Unavailable("session not read"))
                loaded.getOrNull() != null -> deleteAccount(wipePhone = true, onResult)
                else -> finishDelete(wipePhone = true, onResult)
            }
        }
    }

    /**
     * Reads the signed-in account's id, name and email from the server when the phone does not know
     * them yet, as after a sign-in whose details did not come, and keeps them with the tokens.
     * Nothing changes when the server does not answer; tokens it takes no more sign the phone out.
     */
    fun completeSummary() = loaded { session ->
        if (session == null || (session.userName.isNotEmpty() && session.email.isNotEmpty() && session.accountId.isNotEmpty())) return@loaded
        var renewed: Session? = null
        executor.run({
            val client = AccountClient(api) { renewed = it }
            client.renewing(session, client::userInfo)
        }) { result ->
            val outcome = result.getOrNull()
            val fresh = renewed
            when {
                outcome is AccountResult.Done -> change({ it.replace(session, (fresh ?: session).with(outcome.value)) })
                fresh != null -> change({ it.replace(session, fresh) })
                outcome is AccountResult.Refused && outcome.status == AccountClient.UNAUTHORIZED -> change({ it.replace(session, null) })
            }
        }
    }

    /**
     * One sync of the phone with the signed-in account (see [SyncRun]): Done with whether any record
     * was written on the phone. Tokens renewed on the way are kept, whatever the outcome. As the
     * history's pages are written, [onHistoryLeft] hears on the worker how many of its changes are left;
     * [onWritten] hears there of what the run wrote before its end (see [SyncRun]). It stops around the
     * next call to the server once [goesOn], asked on the worker, says no; what was sent then and not
     * heard of comes back at the next sync.
     */
    fun sync(goesOn: () -> Boolean, onHistoryLeft: (Long) -> Unit, onWritten: () -> Unit, onResult: (AccountResult<Boolean>) -> Unit) = loaded { session ->
        if (session == null) {
            onResult(AccountResult.Unavailable(AccountResult.NOT_SIGNED_IN))
            return@loaded
        }
        var renewed: Session? = null
        var learnedId: String? = null
        executor.run({
            val client = AccountClient(api) { renewed = it }
            when (val account = client.renewing(session, client::accountId)) {
                is AccountResult.Done -> {
                    learnedId = account.value
                    // Nothing is sent while the phone holds another account's records: the question before the first sync asks whose they are.
                    if (storage.runHere { SyncOwner.other(it, account.value) } != null) return@run AccountResult.Unavailable(SyncOwner.OTHER_ACCOUNT)
                    val token = (renewed ?: session).accessToken
                    val stopped = AccountResult.Unavailable("sync was turned off")
                    val exchange = { ask: SyncAsk ->
                        if (!goesOn()) stopped else client.sync(token, ask).let { if (goesOn()) it else stopped }
                    }
                    SyncRun(SyncStoredPhone(storage, account.value), exchange, onHistoryLeft = onHistoryLeft, onWritten = onWritten).run()
                }
                is AccountResult.Refused -> account
                is AccountResult.Unavailable -> account
            }
        }) { result ->
            result.exceptionOrNull()?.let { storage.logError(Storage.SYNC_TAG, it) }
            // The class alone: a failure's message can hold a passage's text.
            val outcome = result.getOrElse { AccountResult.Unavailable(it.javaClass.simpleName) }
            // The id is kept too, so the question before the first sync can tell whose records the phone holds.
            val id = learnedId
            val fresh = if (id != null && id != session.accountId) (renewed ?: session).copy(accountId = id) else renewed
            if (fresh == null) onResult(outcome) else change({ it.replace(session, fresh) }) { onResult(outcome) }
        }
    }

    /**
     * Makes [call] for the signed-in account, then hands its session to [onDone]. The answer of a
     * call that does not end well goes to [onResult]; tokens renewed on the way are kept then too,
     * so the next try does not need a sign-in.
     */
    private fun signedInCall(
        call: (AccountClient, accessToken: String) -> AccountResult<Unit>,
        onResult: (AccountResult<Unit>) -> Unit,
        onDone: (Session) -> Unit,
    ) = loaded { session ->
        if (session == null) {
            onResult(AccountResult.Unavailable(AccountResult.NOT_SIGNED_IN))
            return@loaded
        }
        var renewed: Session? = null
        executor.run({
            val client = AccountClient(api) { renewed = it }
            client.renewing(session) { token -> call(client, token) }
        }) { result ->
            val outcome = result.orNotRun()
            val go = { if (outcome is AccountResult.Done) onDone(renewed ?: session) else onResult(outcome) }
            val fresh = renewed
            if (fresh == null) go() else change({ it.replace(session, fresh) }) { go() }
        }
    }

    private fun loaded(then: (Session?) -> Unit) {
        storage.run({ SessionStore(it.device).load() }) { then(it.getOrNull()) }
    }

    /** The one way the session kept on this phone changes: stores [write], tells [news], then [then] whether it was stored. */
    private fun change(write: (SessionStore) -> Unit, then: (stored: Boolean) -> Unit = {}) {
        storage.run({ write(SessionStore(it.device)) }) { stored ->
            if (stored.isSuccess) news.tell()
            then(stored.isSuccess)
        }
    }

    private fun finishDelete(wipePhone: Boolean, onResult: (AccountResult<Unit>) -> Unit) {
        if (!wipePhone) {
            // What stays was synced with an account that is no more: it is the phone's own again.
            storage.runFor(Storage.SYNC_TAG, { it.sync.forget() }) { onResult(AccountResult.Done(Unit)) }
            return
        }
        storage.wipe(Storage.SETTINGS_TAG) { wiped ->
            onResult(
                wiped.fold(
                    onSuccess = { AccountResult.Done(Unit) },
                    onFailure = { AccountResult.Unavailable("phone data not deleted") },
                ),
            )
        }
    }

    private fun Result<AccountResult<Unit>>.orNotRun(): AccountResult<Unit> =
        getOrNull() ?: AccountResult.Unavailable("account call did not run")

    private fun <T> AccountResult<T>.asUnit(): AccountResult<Unit> = when (this) {
        is AccountResult.Done -> AccountResult.Done(Unit)
        is AccountResult.Refused -> this
        is AccountResult.Unavailable -> this
    }
}
