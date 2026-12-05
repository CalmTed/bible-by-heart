package com.calmted.biblebyheart.feedback

import com.calmted.biblebyheart.data.RecordId

/**
 * What a person wrote with the report button, and the few facts that make it readable: the
 * screen they were on, the app's version and Android's. Nothing else: no account, no device id,
 * no contact. It stays on the phone until the API takes it ([ReportQueue]).
 *
 * [id] is made when the report is written and sent with every try, so a report that reaches the
 * API twice is kept there once.
 */
data class Report(
    val id: String,
    val createdAt: Long,
    val text: String,
    val screen: String,
    val appVersion: String,
    val androidVersion: String,
) {
    companion object {
        /** The longest text the API takes, counted as Kotlin and JavaScript both count a string's length. */
        const val TEXT_MAX = 4000

        /** A version the API cannot read is sent as this, so the report still goes. */
        const val UNKNOWN_VERSION = "unknown"

        private val SCREEN = Regex("[A-Za-z0-9_.-]{1,64}")
        private val APP_VERSION_CHARS = Regex("[^0-9A-Za-z.+-]")
        private val ANDROID_VERSION_CHARS = Regex("[^0-9A-Za-z.]")
        private const val APP_VERSION_MAX = 32
        private const val ANDROID_VERSION_MAX = 16

        /**
         * A new report of [text], trimmed, written on [screen] at [now]. The text has to hold
         * something and fit [TEXT_MAX], which the form checks before it calls this; [screen] is
         * one of the app's own plain names. The versions come from the system, so they are only
         * cut to the characters and length the API takes.
         */
        fun write(text: String, screen: String, appVersion: String, androidVersion: String, now: Long): Report {
            val trimmed = text.trim()
            require(trimmed.isNotEmpty()) { "a report holds some text" }
            require(trimmed.length <= TEXT_MAX) { "a report's text is at most $TEXT_MAX characters" }
            require(SCREEN.matches(screen)) { "not a plain screen name: $screen" }
            return Report(
                id = RecordId.random(),
                createdAt = now,
                text = trimmed,
                screen = screen,
                appVersion = version(appVersion, APP_VERSION_CHARS, APP_VERSION_MAX),
                androidVersion = version(androidVersion, ANDROID_VERSION_CHARS, ANDROID_VERSION_MAX),
            )
        }

        private fun version(raw: String, refused: Regex, max: Int): String =
            raw.replace(refused, "").take(max).ifEmpty { UNKNOWN_VERSION }
    }
}
