package com.calmted.biblebyheart.api

/** How one call to the API ended. None of these is an error for the app: it works offline. */
sealed interface ApiResult {
    /** The server answered with a 2xx status; [body] is its text, usually JSON. */
    data class Ok(val body: String) : ApiResult

    /** The server answered with another status; [message] is the text it sent with it. */
    data class Refused(val status: Int, val message: String) : ApiResult

    /**
     * No usable answer: offline, a timeout, or an answer that is not the API's (a Wi-Fi sign-in
     * page, a body too large to be ours). [reason] is for the log.
     */
    data class NoAnswer(val reason: String) : ApiResult

    /** The server speaks a contract this app does not know, so it was not called. */
    data class Incompatible(val serverVersion: String) : ApiResult
}
