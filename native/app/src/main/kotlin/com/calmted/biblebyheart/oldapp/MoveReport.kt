package com.calmted.biblebyheart.oldapp

/** The text of a report about old data that could not be moved, as the person sends it. */
object MoveReport {
    /** Where reports go: the address the old app gave for help. */
    const val ADDRESS = "biblebyheartapp@gmail.com"

    fun text(intro: String, reason: String, appVersion: String, androidVersion: String): String =
        "$intro\n\n$reason\n\nApp $appVersion, Android $androidVersion"
}
