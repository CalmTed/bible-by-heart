package com.calmted.biblebyheart.training

/** The numbers every test generator shares. */
object TestRules {
    /** How many options a choosing test offers, the right one among them. */
    const val OPTION_COUNT = 4

    /** A part of a passage shorter than this many characters is too short to be asked alone. */
    const val MIN_SENTENCE_LENGTH = 20

    /** How many perfect tests in a row earn the next level. */
    const val PERFECT_RUN_TO_LEVEL_UP = 4
}
