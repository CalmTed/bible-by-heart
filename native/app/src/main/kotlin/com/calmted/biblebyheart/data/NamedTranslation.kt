package com.calmted.biblebyheart.data

/**
 * A translation the person named, with no text source: its passages' text is typed, never
 * fetched. Passages and train modes refer to it by [id]; a translation with a text source is
 * referred to by that source's id instead and is not stored here. A deleted one stays as a
 * tombstone so the deletion reaches the other devices.
 */
data class NamedTranslation(
    val id: String,
    val updatedAt: Long,
    val deleted: Boolean = false,
    val name: String,
    /** The language its passages' book names are in. */
    val bookNames: BookNameLanguage,
)

/** A language book names are given in. [code] is what is stored. */
enum class BookNameLanguage(val code: String) {
    ENGLISH("en"),
    UKRAINIAN("uk"),
    RUSSIAN("ru");

    companion object {
        fun of(code: String): BookNameLanguage? = entries.firstOrNull { it.code == code }
    }
}
