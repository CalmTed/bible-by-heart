package com.calmted.biblebyheart.training

/** The numbers every test generator shares. */
object TestRules {
    /** How many options a choosing test offers, the right one among them. */
    const val OPTION_COUNT = 4

    /** A part of a passage shorter than this many characters is too short to be asked alone. */
    const val MIN_SENTENCE_LENGTH = 20

    /** An option showing a passage's text shows at most about this many characters of it. */
    const val OPTION_TEXT_MAX_LENGTH = 50

    /** How many perfect tests in a row earn the next level. */
    const val PERFECT_RUN_TO_LEVEL_UP = 4

    /** How many sentences on each side of an asked part are shown around it while it is typed. */
    const val CONTEXT_SENTENCES = 3

    /**
     * How many times a level 5 check that misses cuts the text back before a miss is a wrong
     * answer; a part of more than two sentences earns one more for each sentence past two.
     */
    const val CHECK_CUTS = 5
}
