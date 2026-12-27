package com.calmted.biblebyheart.data

/**
 * What an editor changed, put on a record as it is stored now. A field the editor left as it opened
 * it keeps the stored value, which a sync may have brought meanwhile, so an editor opened before a
 * sync never undoes what the sync brought.
 */
object Edited {
    /** The [edited] value when the editor changed it from [opened], else the [stored] one. */
    fun <V> value(opened: V, edited: V, stored: V): V = if (edited != opened) edited else stored

    /** The [stored] ids, without those the editor took off since [opened], with those it put on. */
    fun ids(opened: List<String>, edited: List<String>, stored: List<String>): List<String> {
        val off = opened.toSet() - edited.toSet()
        val on = edited.filter { it !in opened }
        return (stored.filter { it !in off } + on).distinct()
    }
}
