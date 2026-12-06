package com.calmted.biblebyheart.training

/**
 * Where a training session stands: its [tests], the one being asked, and the option [picked] in
 * it, if any. A right pick moves on to the next test; a wrong one asks the same test again.
 */
data class TrainingRun(
    val tests: List<AskedTest>,
    val current: Int = 0,
    val picked: Int? = null,
) {
    /** The test being asked; null once every test is done. */
    val test: AskedTest?
        get() = tests.getOrNull(current)

    val finished: Boolean
        get() = current >= tests.size

    val pickedRight: Boolean
        get() = picked != null && picked == test?.right

    val pickedWrong: Boolean
        get() = picked != null && picked != test?.right

    /** Picks [option] in the test being asked; a test already answered keeps its answer. */
    fun pick(option: Int): TrainingRun {
        val test = test ?: return this
        if (picked != null || option !in test.options.indices) return this
        return copy(picked = option)
    }

    /** After a right pick the next test, after a wrong one the same test again, else no change. */
    fun next(): TrainingRun = when {
        pickedRight -> copy(current = current + 1, picked = null)
        pickedWrong -> copy(picked = null)
        else -> this
    }
}
