package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.data.PassageLevel

/**
 * Where a training session stands: its [tests], the one being asked, the answer [picked] in it,
 * if any, the [wrongs] given to it, the done test the person is [looking] back at, if any,
 * the banked words [putBack] into the gaps of the one being asked, in the order they went in, and
 * the passage [typed] in it so far, null for where its typing starts.
 * A right answer moves on to the next test; a wrong one asks the same test again. A right word
 * only fills its gap: the test is answered by the address once every gap is filled, and the words
 * put back stay through a wrong answer. A right word taken while typing only goes into the text;
 * the typed text answers the test once it is whole, or asks the address when the test has one to
 * pick. A wrong word taken starts the typing again; a wrong address keeps the text.
 *
 * Level 5's text is [check]ed instead: a right check answers the test, or asks the address;
 * a check that misses while [cuts] are left cuts the text back, the [hint] letter at its end; the
 * miss after the last cut is a wrong answer, and Continue starts the typing again. A text once
 * [textChecked] stays through a wrong address.
 *
 * Only text typed a letter at a time is [keyedIn]: text put in at once, pasted or a whole word a
 * keyboard suggests, is refused, the person [warned] the first time; the next time it is a wrong
 * answer, and Continue starts the typing again. The warning stays for the rest of the test.
 */
data class TrainingRun(
    val tests: List<AskedTest>,
    val current: Int = 0,
    val picked: Answer? = null,
    val wrongs: List<Answer> = emptyList(),
    val looking: Int? = null,
    val putBack: List<Int> = emptyList(),
    val typed: String? = null,
    val cuts: Int = 0,
    val hint: Int? = null,
    val textChecked: Boolean = false,
    val warned: Boolean = false,
) {
    /** How many times the test being asked was missed. */
    val missed: Int
        get() = wrongs.size

    /** Whether the test being asked has gaps to fill or text to type before its address is asked. */
    val filling: Boolean
        get() {
            val test = test ?: return false
            return test.gaps?.let { putBack.size < it.count } == true ||
                test.typing?.let { !it.done(typedText) || (it.checked && !textChecked) } == true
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
     * and shows its wrong answer, or once [spent] milliseconds on it reach its [timeToStepBack]
     * while it is not answered right; never above the level the passage has earned; null otherwise
     * and at the first level.
     */
    fun stepBack(spent: Long): PassageLevel? {
        val test = test ?: return null
        val level = test.level
        if (looking != null || pickedRight || level == PassageLevel.entries.first()) return null
        val missedEnough = pickedWrong && missed >= MISSES_TO_STEP_BACK
        val longEnough = timeToStepBack(level)?.let { spent >= it } == true
        if (!missedEnough && !longEnough) return null
        return minOf(PassageLevel.entries[level.ordinal - 1], test.standing.reached)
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
        return copy(picked = answer, wrongs = if (test.isRight(answer)) wrongs else wrongs + answer)
    }

    /**
     * Puts [text] in the field of the test being asked while its text is typed. Once the text is
     * whole it answers the test, unless the test asks the address after it.
     */
    fun type(text: String): TrainingRun {
        val typing = test?.typing ?: return this
        if (picked != null || looking != null || !filling) return this
        if (typing.checked) {
            // The hint letter stays while the text still holds it where the cut left it.
            val keepsHint = hint != null && text.length > hint && text.take(hint + 1) == typedText.take(hint + 1)
            return copy(typed = text, hint = if (keepsHint) hint else null)
        }
        val next = copy(typed = text)
        return if (typing.done(text) && test?.place == null) next.copy(picked = Answer.Typed(text)) else next
    }

    /**
     * Puts [text] in the field as [type] does when at most one letter came in at once; else
     * refuses it, warning the first time and answering wrong the next.
     */
    fun keyIn(text: String): TrainingRun {
        if (test?.typing == null || picked != null || looking != null || !filling) return this
        if (insertedAtOnce(typedText, text) <= 1) return type(text)
        if (!warned) return copy(warned = true)
        return Answer.Pasted(typedText).let { copy(picked = it, wrongs = wrongs + it, hint = null) }
    }

    /**
     * Checks the text typed in a test that is checked as a whole. A whole text answers the test,
     * or asks the address when the test has one to pick; one that is not cuts it back while cuts
     * are left, else answers wrong.
     */
    fun check(): TrainingRun {
        val test = test ?: return this
        val typing = test.typing ?: return this
        if (!typing.checked || picked != null || looking != null || !filling) return this
        val text = typedText
        if (typing.done(text)) {
            return if (test.place == null) copy(picked = Answer.Typed(text), hint = null) else copy(textChecked = true, hint = null)
        }
        if (cuts < (typing.cuts ?: 0)) {
            val cut = typing.cut(text)
            // A cut that is the whole text has no letter left to give: only what was added after it goes.
            return copy(typed = cut, cuts = cuts + 1, hint = if (typing.done(cut)) null else cut.length - 1)
        }
        return Answer.Typed(text).let { copy(picked = it, wrongs = wrongs + it, hint = null) }
    }

    /** Picks the option [index] in the test being asked. */
    fun pick(index: Int): TrainingRun = pick(Answer.Option(index))

    /** After a right answer the next test, after a wrong one the same test again, else no change. */
    fun next(): TrainingRun = when {
        looking != null -> this
        pickedRight -> copy(current = current + 1, picked = null, wrongs = emptyList(), putBack = emptyList(), typed = null, cuts = 0, hint = null, textChecked = false, warned = false)
        // A wrong word starts the typing again; a wrong address keeps the text.
        pickedWrong -> if (picked is Answer.At) copy(picked = null) else copy(picked = null, typed = null, cuts = 0, hint = null)
        else -> this
    }

    /**
     * Asks [test] in place of the test being asked, unanswered and not missed yet; its answer
     * counts as the other's would. A right answer on its way to the next test is not replaced.
     */
    fun replace(test: AskedTest): TrainingRun {
        if (finished || pickedRight || looking != null) return this
        return copy(tests = tests.toMutableList().also { it[current] = test }, picked = null, wrongs = emptyList(), putBack = emptyList(), typed = null, cuts = 0, hint = null, textChecked = false, warned = false)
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

        private const val MINUTE_MS = 60_000L

        /** How long one test at [level] is worked on before the level below is offered; null where time does not offer it. */
        fun timeToStepBack(level: PassageLevel): Long? = when (level) {
            PassageLevel.FOUR -> 5 * MINUTE_MS
            PassageLevel.FIVE -> 10 * MINUTE_MS
            else -> null
        }

        /** How many characters [after] holds that [before] did not, where the two differ. */
        fun insertedAtOnce(before: String, after: String): Int {
            val prefix = before.commonPrefixWith(after).length
            val suffix = before.drop(prefix).commonSuffixWith(after.drop(prefix)).length
            return after.length - prefix - suffix
        }
    }
}
