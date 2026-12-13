package com.calmted.biblebyheart.data

/** A language book names are given in. [code] is what is stored. */
enum class BookNameLanguage(val code: String) {
    ENGLISH("en"),
    UKRAINIAN("uk"),
    RUSSIAN("ru");

    companion object {
        fun of(code: String): BookNameLanguage? = entries.firstOrNull { it.code == code }
    }
}
