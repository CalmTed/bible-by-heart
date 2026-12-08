package com.calmted.biblebyheart.account

import com.calmted.biblebyheart.api.ApiClient
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.TaskExecutor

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
    fun logIn(email: String, password: String, onResult: (AccountResult<Unit>) -> Unit) {
        var answered: Session? = null
        executor.run({ AccountClient(api) { answered = it }.logIn(email, password) }) { result ->
            result.fold(
                onSuccess = { outcome ->
                    if (outcome is AccountResult.Done) keep(answered, onResult) else onResult(outcome.asUnit())
                },
                onFailure = { onResult(AccountResult.Unavailable("sign-in did not run")) },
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

    private fun <T> AccountResult<T>.asUnit(): AccountResult<Unit> = when (this) {
        is AccountResult.Done -> AccountResult.Done(Unit)
        is AccountResult.Refused -> this
        is AccountResult.Unavailable -> this
    }
}
