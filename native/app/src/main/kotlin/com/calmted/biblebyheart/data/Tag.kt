package com.calmted.biblebyheart.data

/**
 * A tag the person puts on passages. Passages refer to it by [id], so renaming it changes no
 * passage. A deleted tag stays as a tombstone so the deletion reaches the other devices.
 */
data class Tag(
    val id: String,
    val updatedAt: Long,
    val deleted: Boolean = false,
    /** The record this one was joined into, when a sync found the two were one; its tests count there. */
    val joinedInto: String? = null,
    val name: String,
) {
    companion object {
        /** The name of the built-in archive tag: a passage carrying it is archived. */
        const val ARCHIVED_NAME = "Archived"
    }
}
