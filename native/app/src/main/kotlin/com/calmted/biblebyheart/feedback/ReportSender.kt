package com.calmted.biblebyheart.feedback

import com.calmted.biblebyheart.api.ApiClient
import com.calmted.biblebyheart.api.ApiEndpoint
import com.calmted.biblebyheart.api.ApiResult
import com.calmted.biblebyheart.json.JsonObject
import com.calmted.biblebyheart.json.JsonString

/** Hands one [Report] to the API. The call blocks: run it on the task executor. */
class ReportSender(private val api: ApiClient) {
    enum class Outcome {
        /** The API has the report, now or from an earlier try. */
        TAKEN,

        /** The API will never take this report as it is, so trying again cannot help. */
        REFUSED,

        /** Not now: offline, the server is busy or limits how many reports it takes. */
        LATER,
    }

    fun send(report: Report): Outcome =
        when (val result = api.call(ApiClient.Method.POST, ApiEndpoint.FEEDBACK_REPORT, body(report))) {
            is ApiResult.Ok -> Outcome.TAKEN
            // The API answers a report it cannot read with 400; every other refusal (too many
            // reports, a server error, a server without this endpoint yet) can pass.
            is ApiResult.Refused -> if (result.status == BAD_REQUEST) Outcome.REFUSED else Outcome.LATER
            is ApiResult.NoAnswer, is ApiResult.Incompatible -> Outcome.LATER
        }

    private fun body(report: Report) = JsonObject(
        mapOf(
            "id" to JsonString(report.id),
            "text" to JsonString(report.text),
            "screen" to JsonString(report.screen),
            "appVersion" to JsonString(report.appVersion),
            "androidVersion" to JsonString(report.androidVersion),
        ),
    )

    private companion object {
        const val BAD_REQUEST = 400
    }
}
