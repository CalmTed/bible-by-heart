package com.calmted.biblebyheart.account

import com.calmted.biblebyheart.api.ApiClient
import com.calmted.biblebyheart.api.LoginResponse
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.TaskExecutor
import com.calmted.biblebyheart.ui.AppLanguage

/**
 * The account calls as the screens make them. The call runs on [executor] and its answer reaches
 * [onResult] on the main thread. A sign-in keeps its session in [storage] before it reports Done,
 * so Done always means the session is on the phone.
 */
class AccountFlows(
    private val api: ApiClient,
    private val executor: TaskExecutor,
    private val storage: Storage,
) {
    /** Signs in with [email] (or a user name) and [password]. */
    fun logIn(email: String, password: String, onResult: (AccountResult<Unit>) -> Unit) =
        signIn(onResult) { it.logIn(email, password) }

    /** Signs in with the [idToken] Google made for this app, making the account, with mails in [language], when there is none. */
    fun logInWithGoogle(idToken: String, language: AppLanguage?, onResult: (AccountResult<Unit>) -> Unit) =
        signIn(onResult) { it.logInWithGoogle(idToken, language) }

    private fun signIn(onResult: (AccountResult<Unit>) -> Unit, call: (AccountClient) -> AccountResult<LoginResponse>) {
        var answered: Session? = null
        executor.run({
            val client = AccountClient(api) { answered = it }
            val outcome = call(client)
            val session = answered
            if (outcome is AccountResult.Done && session != null) {
                // The name and email are kept with the tokens, so the settings can show them without a call.
                (client.userInfo(session.accessToken) as? AccountResult.Done)?.let { info ->
                    answered = session.copy(userName = info.value.userName, email = info.value.email)
                }
            }
            outcome
        }) { result ->
            result.fold(
                onSuccess = { outcome ->
                    if (outcome is AccountResult.Done) keep(answered, onResult) else onResult(outcome.asUnit())
                },
                onFailure = { onResult(AccountResult.Unavailable("sign-in did not run")) },
            )
        }
    }

    /**
     * Ends the session on this phone and, when the server can be reached, on the server. The phone
     * forgets the tokens either way.
     */
    fun logOut(onResult: (AccountResult<Unit>) -> Unit) {
        storage.run({ SessionStore(it.device).load() }) { loaded ->
            val session = loaded.getOrNull()
            if (session == null) {
                onResult(AccountResult.Done(Unit))
                return@run
            }
            executor.run({ AccountClient(api) { }.logOut(session.accessToken) }) {
                storage.run({ SessionStore(it.device).clear() }) { onResult(AccountResult.Done(Unit)) }
            }
        }
    }

    /**
     * Removes the signed-in account from the server and signs the phone out. With [wipePhone] the
     * phone's own data is replaced by an empty state as well, and that is not undone. A refreshed
     * session is kept even when the removal is refused, so the next try does not need a sign-in.
     */
    fun deleteAccount(wipePhone: Boolean, onResult: (AccountResult<Unit>) -> Unit) {
        storage.run({ SessionStore(it.device).load() }) { loaded ->
            val session = loaded.getOrNull()
            if (session == null) {
                onResult(AccountResult.Unavailable("not signed in"))
                return@run
            }
            var renewed: Session? = null
            executor.run({
                val client = AccountClient(api) { renewed = it }
                val first = client.remove(session.accessToken)
                if (first is AccountResult.Refused && first.status == UNAUTHORIZED) {
                    when (val refreshed = client.refresh(session)) {
                        is AccountResult.Done -> client.remove(refreshed.value.accessToken)
                        is AccountResult.Refused -> refreshed.asUnit()
                        is AccountResult.Unavailable -> refreshed.asUnit()
                    }
                } else {
                    first
                }
            }) { result ->
                val outcome = result.getOrNull() ?: AccountResult.Unavailable("account call did not run")
                if (outcome is AccountResult.Done) {
                    storage.run({ SessionStore(it.device).clear() }) { finishDelete(wipePhone, onResult) }
                } else {
                    renewed?.let { fresh -> storage.run({ SessionStore(it.device).save(fresh) }) { } }
                    onResult(outcome)
                }
            }
        }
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

    private fun finishDelete(wipePhone: Boolean, onResult: (AccountResult<Unit>) -> Unit) {
        if (!wipePhone) {
            onResult(AccountResult.Done(Unit))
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

    /** Makes an account; it is not signed in until [logIn]. */
    fun createAccount(userName: String, email: String, password: String, onResult: (AccountResult<Unit>) -> Unit) {
        executor.run({ AccountClient(api) { }.register(userName, email, password, null) }) { result ->
            result.fold(
                onSuccess = { onResult(it.asUnit()) },
                onFailure = { onResult(AccountResult.Unavailable("registration did not run")) },
            )
        }
    }

    /** Asks for a reset link to [email]; the answer is the same whether or not an account has that address. */
    fun requestPasswordReset(email: String, onResult: (AccountResult<Unit>) -> Unit) {
        runCall({ AccountClient(api) { }.requestPasswordReset(email) }, onResult)
    }

    /** Sets [password] with the reset [code] from the email. */
    fun confirmPasswordReset(code: String, password: String, onResult: (AccountResult<Unit>) -> Unit) {
        runCall({ AccountClient(api) { }.confirmPasswordReset(code, password) }, onResult)
    }

    private fun runCall(call: () -> AccountResult<Unit>, onResult: (AccountResult<Unit>) -> Unit) {
        executor.run(call) { result ->
            result.fold(
                onSuccess = onResult,
                onFailure = { onResult(AccountResult.Unavailable("account call did not run")) },
            )
        }
    }

    private fun keep(session: Session?, onResult: (AccountResult<Unit>) -> Unit) {
        if (session == null) {
            onResult(AccountResult.Unavailable("no session came back"))
            return
        }
        storage.run({ SessionStore(it.device).save(session) }) { kept ->
            val outcome: AccountResult<Unit> = kept.fold(
                onSuccess = { AccountResult.Done(Unit) },
                onFailure = { AccountResult.Unavailable("session not kept") },
            )
            onResult(outcome)
        }
    }

    private companion object {
        /** The status the API answers an expired or unknown access token with. */
        const val UNAUTHORIZED = 401
    }

    private fun <T> AccountResult<T>.asUnit(): AccountResult<Unit> = when (this) {
        is AccountResult.Done -> AccountResult.Done(Unit)
        is AccountResult.Refused -> this
        is AccountResult.Unavailable -> this
    }
}
