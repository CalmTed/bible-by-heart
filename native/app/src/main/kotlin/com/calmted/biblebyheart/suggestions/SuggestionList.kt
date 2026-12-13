package com.calmted.biblebyheart.suggestions

import com.calmted.biblebyheart.api.ApiClient
import com.calmted.biblebyheart.api.ApiEndpoint
import com.calmted.biblebyheart.api.ApiResult
import java.io.IOException

/**
 * Which list of suggestions a picker shows: the one bbh-api serves, so a passage added, removed or
 * moved on its admin page shows with no new version of the app; the one the app ships when the
 * server does not answer within [WAIT_MS], or answers a list this app cannot read.
 *
 * The served list is kept for the process and shown at once from then on, while the server is asked
 * again for the next picker. An answer that comes after a list was shown is kept for the next one
 * too, so the passages never change under the finger. Call it on the main
 * thread; [serve] and [ship] work elsewhere and answer there, and [later] runs its work there after
 * the milliseconds given.
 */
class SuggestionList(
    private val serve: (onAnswer: (Result<Suggestions>) -> Unit) -> Unit,
    private val ship: (onRead: (Result<Suggestions>) -> Unit) -> Unit,
    private val later: (millis: Long, work: () -> Unit) -> Unit,
    private val report: (String, Throwable) -> Unit,
) {
    private var served: Suggestions? = null

    fun load(onLoaded: (Result<Suggestions>) -> Unit) {
        val kept = served
        var settled = kept != null
        if (kept != null) onLoaded(Result.success(kept))
        fun shipped() {
            if (settled) return
            settled = true
            ship(onLoaded)
        }
        serve { answer ->
            answer.fold(
                onSuccess = { list ->
                    served = list
                    if (!settled) {
                        settled = true
                        onLoaded(answer)
                    }
                },
                onFailure = { error ->
                    report("Suggestions not served", error)
                    shipped()
                },
            )
        }
        if (!settled) later(WAIT_MS, ::shipped)
    }

    companion object {
        /** How long a picker waits for the server: long enough for a slow connection, short enough not to seem stuck. */
        const val WAIT_MS = 2_500L

        /** The list [api] serves. The call blocks: run it on the task executor. */
        fun fetch(api: ApiClient): Suggestions =
            when (val result = api.call(ApiClient.Method.GET, ApiEndpoint.SUGGESTION_LIST)) {
                is ApiResult.Ok -> Suggestions.read(result.body)
                is ApiResult.Refused -> throw IOException("refused ${result.status}: ${result.message}")
                is ApiResult.NoAnswer -> throw IOException(result.reason)
                is ApiResult.Incompatible -> throw IOException("incompatible server ${result.serverVersion}")
            }
    }
}
