package com.calmted.biblebyheart.data

/** The levels [from] to [to], both included; all five unless narrowed. */
data class LevelRange(val from: PassageLevel = PassageLevel.ONE, val to: PassageLevel = PassageLevel.FIVE) {
    init {
        require(from <= to) { "range from $from to $to" }
    }

    operator fun contains(level: PassageLevel): Boolean = level in from..to

    /**
     * The range a tap on [level] makes: a level outside it stretches the nearer end out to it; a
     * level inside it pulls the nearer end in to it, the upper end when both are as near.
     */
    fun tapped(level: PassageLevel): LevelRange = when {
        level < from -> copy(from = level)
        level > to -> copy(to = level)
        level.ordinal - from.ordinal < to.ordinal - level.ordinal -> copy(from = level)
        else -> copy(to = level)
    }

    companion object {
        /**
         * The smallest range that holds every level not in [hidden], for a filter stored as levels
         * hidden one by one; all five when every level is hidden.
         */
        fun around(hidden: Set<PassageLevel>): LevelRange {
            val shown = PassageLevel.entries.filter { it !in hidden }
            return if (shown.isEmpty()) LevelRange() else LevelRange(shown.first(), shown.last())
        }
    }
}
