package com.calmted.biblebyheart.data

/**
 * The kinds of test. The tens say the passage level a test belongs to; the second kind of a
 * level ends in 1, level 3's "in order" kind in 2. [code] is what is stored.
 */
enum class TestLevel(val code: Int, val passageLevel: PassageLevel) {
    L10(10, PassageLevel.ONE),
    L11(11, PassageLevel.ONE),
    L20(20, PassageLevel.TWO),
    L21(21, PassageLevel.TWO),
    L30(30, PassageLevel.THREE),
    L32(32, PassageLevel.THREE),
    L40(40, PassageLevel.FOUR),
    L50(50, PassageLevel.FIVE);

    companion object {
        fun of(code: Int): TestLevel? = entries.firstOrNull { it.code == code }
    }
}
