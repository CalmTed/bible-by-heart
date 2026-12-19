package com.calmted.biblebyheart.data

/**
 * How far levels rise by themselves: up to [level], never past it. [code] is what is stored, never
 * renamed.
 */
enum class LevelTarget(val code: String, val level: PassageLevel) {
    /** The address of the passage, known from its text. */
    ADDRESS("address", PassageLevel.TWO),

    /** The text typed with the next words in sight. */
    WORDS("words", PassageLevel.FOUR),

    /** Every level, the whole text typed by hand. */
    WHOLE("whole", PassageLevel.FIVE);

    companion object {
        /** The target until the person chooses one. */
        val UNCHOSEN = ADDRESS

        fun of(code: String): LevelTarget? = entries.firstOrNull { it.code == code }

        /**
         * The target of a person whose passages earned levels before there was one, the highest of
         * them [earned]: the lowest that reaches it. Null when [UNCHOSEN] does.
         */
        fun reaching(earned: PassageLevel): LevelTarget? = entries.first { it.level >= earned }.takeIf { it != UNCHOSEN }
    }
}
