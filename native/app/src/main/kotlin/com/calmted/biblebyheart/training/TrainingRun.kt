package com.calmted.biblebyheart.training

/**
 * Where a training session stands: its [tests], the one being asked, the answer [picked] in it,
 * if any, and the done test the person is [looking] back at, if any. A right answer moves on to
 * the next test; a wrong one asks the same test again.
 */
data class TrainingRun(
    val tests: List<AskedTest>,
    val current: Int = 0,
    val picked: Answer? = null,
    val looking: Int? = null,
) {
    /** The test being asked; null once every test is done. */
    val test: AskedTest?
        get() = tests.getOrNull(current)

    /** Where the screen stands: the done test looked back at, else the one being asked. */
    val shown: Int
        get() = looking ?: current

    val finished: Boolean
        get() = current >= tests.size

    val pickedRight: Boolean
        get() = picked?.let { test?.isRight(it) } == true

    val pickedWrong: Boolean
        get() = picked?.let { test?.isRight(it) } == false

    /** Gives [answer] to the test being asked, if it takes it; a test already answered keeps its answer. */
    fun pick(answer: Answer): TrainingRun {
        val test = test ?: return this
        if (picked != null || looking != null || !test.takes(answer)) return this
        return copy(picked = answer)
    }

    /** Picks the option [index] in the test being asked. */
    fun pick(index: Int): TrainingRun = pick(Answer.Option(index))

    /** After a right answer the next test, after a wrong one the same test again, else no change. */
    fun next(): TrainingRun = when {
        looking != null -> this
        pickedRight -> copy(current = current + 1, picked = null)
        pickedWrong -> copy(picked = null)
        else -> this
    }

    /**
     * Looks back at the done test [index], or comes back to the one being asked when [index] is
     * it. A right answer on its way to the next test is not interrupted.
     */
    fun lookAt(index: Int): TrainingRun = when {
        finished || pickedRight -> this
        index == current -> copy(looking = null)
        index in 0 until current -> copy(looking = index)
        else -> this
    }
}
