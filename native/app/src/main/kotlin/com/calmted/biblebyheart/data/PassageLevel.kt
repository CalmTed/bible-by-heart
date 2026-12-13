package com.calmted.biblebyheart.data

/**
 * The five levels of a passage, from recognizing it to typing it whole. [number] is what is
 * stored.
 */
enum class PassageLevel(val number: Int) {
    ONE(1),
    TWO(2),
    THREE(3),
    FOUR(4),
    FIVE(5);

    companion object {
        fun of(number: Int): PassageLevel? = entries.firstOrNull { it.number == number }
    }
}
