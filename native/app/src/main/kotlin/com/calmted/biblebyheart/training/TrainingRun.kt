package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.data.PassageLevel

/**
 * Where a training session stands: its [tests], the one being asked, the answer [picked] in it,
 * if any, how many times it was [missed], the done test the person is [looking] back at, if any,
 * the banked words [putBack] into the gaps of the one being asked, in the order they went in, and
 * the passage [typed] in it so far, null for where its typing starts.
 * A right answer moves on to the next test; a wrong one asks the same test again. A right word
 * only fills its gap: the test is answered by the address once every gap is filled, and the words
 * put back stay through a wrong answer. A right word taken while typing only goes into the text;
 * the typed text answers the test once it is whole, or asks the address when the test has one to
 * pick. A wrong word taken starts the typing again; a wrong address keeps the text.
 */
data class TrainingRun(
    val tests: List<AskedTest>,
    val current: Int = 0,
    val picked: Answer? = null,
    val missed: Int = 0,
    val looking: Int? = null,
    val putBack: List<Int> = emptyList(),
    val typed: String? = null,
) {
    /** Whether the test being asked has gaps to fill or text to type before its address is asked. */
    val filling: Boolean
        get() {
            val test = test ?: return false
            return test.gaps?.let { putBack.size < it.count } == true ||
                test.typing?.let { !it.done(typedText) } == true
        }

    /** The text typed in the test being asked, its typing's start until something else is typed. */
    val typedText: String
        get() = typed ?: test?.typing?.start.orEmpty()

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

    /**
     * The level below the test being asked, offered once it is missed [MISSES_TO_STEP_BACK] times
     * and shows its wrong answer; null otherwise and at the first level.
     */
    val stepBack: PassageLevel?
        get() {
            val level = test?.level ?: return null
            if (!pickedWrong || looking != null || missed < MISSES_TO_STEP_BACK || level == PassageLevel.entries.first()) return null
            return PassageLevel.entries[level.ordinal - 1]
        }

    /**
     * Gives [answer] to the test being asked, if it takes it now: a word for the next gap while
     * gaps are left, the address once they are filled. A right word goes into its gap; a test
     * already answered keeps its answer.
     */
    fun pick(answer: Answer): TrainingRun {
        val test = test ?: return this
        if (picked != null || looking != null || !test.takes(answer)) return this
        if ((test.gaps != null || test.typing != null) && answer.fills != filling) return this
        if (answer is Answer.Word) {
            if (answer.gap != putBack.size || answer.word in putBack) return this
            if (test.isRight(answer)) return copy(putBack = putBack + answer.word)
        }
        if (answer is Answer.Taken) {
            if (answer.typed != typedText) return this
            if (test.isRight(answer)) return test.typing?.take(answer.typed, answer.word)?.let(::type) ?: this
        }
        // The whole text answers only as it is typed, through [type].
        if (answer is Answer.Typed) return this
        return copy(picked = answer, missed = if (test.isRight(answer)) missed else missed + 1)
    }

    /**
     * Puts [text] in the field of the test being asked while its text is typed. Once the text is
     * whole it answers the test, unless the test asks the address after it.
     */
    fun type(text: String): TrainingRun {
        val typing = test?.typing ?: return this
        if (picked != null || looking != null || !filling) return this
        val next = copy(typed = text)
        return if (typing.done(text) && test?.place == null) next.copy(picked = Answer.Typed(text)) else next
    }

    /** Picks the option [index] in the test being asked. */
    fun pick(index: Int): TrainingRun = pick(Answer.Option(index))

    /** After a right answer the next test, after a wrong one the same test again, else no change. */
    fun next(): TrainingRun = when {
        looking != null -> this
        pickedRight -> copy(current = current + 1, picked = null, missed = 0, putBack = emptyList(), typed = null)
        pickedWrong -> copy(picked = null, typed = if (picked is Answer.Taken) null else typed)
        else -> this
    }

    /**
     * Asks [test] in place of the test being asked, unanswered and not missed yet; its answer
     * counts as the other's would. A right answer on its way to the next test is not replaced.
     */
    fun replace(test: AskedTest): TrainingRun {
        if (finished || pickedRight || looking != null) return this
        return copy(tests = tests.toMutableList().also { it[current] = test }, picked = null, missed = 0, putBack = emptyList(), typed = null)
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

    companion object {
        /** How many misses of the same test offer to step back a level. */
        const val MISSES_TO_STEP_BACK = 3
    }
}
