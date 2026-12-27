package com.calmted.biblebyheart.ui.theme

import java.time.LocalDate

/**
 * The day whose season home's picture and the app's colors follow: today, or the day set by hand
 * in the developer group to look at its season. Only the look follows it, never what is trained or
 * counted, and it is forgotten when the app's process ends.
 */
object SeasonDay {
    /** The day set by hand; null for today. Set and read on the main thread. */
    var tried: LocalDate? = null

    fun get(): LocalDate = tried ?: LocalDate.now()

    /** The day [text] names as 2027-03-26; null when it names none. */
    fun parse(text: String): LocalDate? =
        if (DATE.matches(text)) runCatching { LocalDate.parse(text) }.getOrNull() else null

    private val DATE = Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")
}
