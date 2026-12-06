package com.calmted.biblebyheart.training

/**
 * Level 2's second kind, finding a passage by typing its first words: the [passages] it can be
 * found among, the right one included. From [FROM] letters typed, at most [SHOWN] passages whose
 * text starts with what is typed rise to be picked, in the order of [passages]; case is ignored.
 */
data class FirstWords(val passages: List<Found>) {
    /** A passage that can be found: its id and its whole text. */
    data class Found(val passageId: String, val text: String)

    /** The passages that start with [typed]; none while fewer than [FROM] letters are typed. */
    fun found(typed: String): List<Found> {
        if (typed.length < FROM) return emptyList()
        return passages.asSequence().filter { it.text.startsWith(typed, ignoreCase = true) }.take(SHOWN).toList()
    }

    /** The text of the passage [passageId], or null when it cannot be found here. */
    fun textOf(passageId: String): String? = passages.firstOrNull { it.passageId == passageId }?.text

    companion object {
        /** How many letters are typed before any passage rises. */
        const val FROM = 2

        /** How many found passages rise at most. */
        const val SHOWN = 3

        /**
         * What a found passage shows of its [text]: its start, cut with "..." past
         * [TestRules.OPTION_TEXT_MAX_LENGTH] characters, yet never shorter than the [typed] part.
         */
        fun shown(text: String, typed: String = ""): String {
            if (text.length < TestRules.OPTION_TEXT_MAX_LENGTH) return text
            val length = maxOf(TestRules.OPTION_TEXT_MAX_LENGTH, typed.length + MORE_THAN_TYPED)
            if (length >= text.length) return text
            return text.take(length).trim().dropLast(1) + "..."
        }

        /** How many characters a found passage shows past a typed part that reaches the usual cut. */
        private const val MORE_THAN_TYPED = 20
    }
}
