package com.calmted.biblebyheart.ui.motion

/**
 * Where the rows of a list stood before it changed, so each one can start its way to its new place
 * from there: [tops] of the rows that were in sight, by id, in a list [height] pixels high that
 * held [ids], in their order.
 */
class RowPlaces(private val ids: List<String>, private val tops: Map<String, Float>, private val height: Float) {
    private val indexes = ids.withIndex().associate { (index, id) -> id to index }
    private val firstSeen = tops.keys.mapNotNull(indexes::get).minOrNull() ?: 0

    /**
     * How far from its place, now [top] pixels down, the row [id] of [rowHeight] pixels starts: at
     * the place it had, or, when it was out of sight, at the edge it was behind. Null for a row
     * that was not in the list, which has no place to come from.
     */
    fun offset(id: String, top: Float, rowHeight: Float): Float? {
        tops[id]?.let { return it - top }
        val index = indexes[id] ?: return null
        return if (index < firstSeen) -rowHeight - top else height - top
    }
}
