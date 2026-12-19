package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.TestTry
import kotlin.random.Random

/**
 * Where a training session stands: its [tests], the one being asked, the answer [picked] in it,
 * if any, the [wrongs] given to it, the done test the person is [looking] back at, if any,
 * the banked words [putBack] into the gaps of the one being asked, in the order they went in, and
 * the passage [typed] in it so far, null for where its typing starts.
 * A right answer moves on to the next test. A wrong one moves the test [MISSED_MOVES_AHEAD] tests
 * later, or to the end when fewer are left, and the next test is asked in its place; the last test
 * left is asked again at once. A missed test comes back with what it offers in a new order, the
 * right option in another place, so it is answered by reading, not by where the answer stood. A test moved later is [waiting] with its misses, tries and time, and
 * comes back where its wrong answer left it. A right word only fills its gap: the test is
 * answered by the address once every gap is filled, and the words put back stay through a wrong
 * answer. A right word taken while typing only goes into the text;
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
    val waiting: Map<Int, Waiting> = emptyMap(),
) {
    /**
     * A missed test moved later in the session, as it comes back: its [wrongs], the words [putBack]
     * and text [typed] it keeps, its level 5 [cuts] and [textChecked], whether it [warned] about
     * pasting, and the [tries] and milliseconds [spent] on it so far. The entry of the test being
     * asked stays until it is answered right, replaced or moved again.
     */
    data class Waiting(
        val wrongs: List<Answer>,
        val putBack: List<Int>,
        val typed: String?,
        val cuts: Int,
        val textChecked: Boolean,
        val warned: Boolean,
        val tries: List<TestTry>,
        val spent: Long,
    )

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

    /** Whether the test [index] is done: answered right, now or before. Only then it shows its passage's whole text. */
    fun isDone(index: Int): Boolean = index < current || (index == current && pickedRight)

    /** The passages of the tests done so far. */
    val trained: Set<String>
        get() = tests.filterIndexed { index, _ -> isDone(index) }.mapTo(HashSet()) { it.planned.passageId }

    val pickedRight: Boolean
        get() = picked?.let { test?.isRight(it) } == true

    /**
     * Whether the test, answered right, stays on the passage's whole text until Continue: it asked
     * only a part, so the person reads the rest. One that asked all of it [movesOn] by itself.
     */
    val waits: Boolean
        get() = pickedRight && test?.whole?.isPartAsked == true

    val movesOn: Boolean
        get() = pickedRight && !waits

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

    /**
     * After a right answer the next test; after a wrong one the next test with the missed one moved
     * later, taking the [tries] at it and the milliseconds [spent] on it along, or the same test
     * again when it is the last, what it offers reordered by [random]; else no change.
     */
    fun next(tries: List<TestTry> = emptyList(), spent: Long = 0L, random: Random = Random.Default): TrainingRun {
        if (looking != null) return this
        if (pickedRight) return asking(current + 1, tests, waiting - current)
        if (!pickedWrong) return this
        val missedTest = test ?: return this
        val order = newOrder(missedTest, random)
        val reordered = tests.toMutableList().also { it[current] = missedTest.reordered(order) }
        // Options picked wrong keep pointing at the same options in their new places.
        val wrongsNow = wrongs.map { if (it is Answer.Option) Answer.Option(order.indexOf(it.index)) else it }
        // A wrong word starts the typing again; a wrong address keeps the text.
        val again = if (picked is Answer.At) {
            copy(tests = reordered, picked = null, wrongs = wrongsNow)
        } else {
            copy(tests = reordered, picked = null, wrongs = wrongsNow, typed = null, cuts = 0, hint = null)
        }
        val later = minOf(current + MISSED_MOVES_AHEAD, tests.size - 1)
        if (later == current) return again
        val moved = reordered.apply { add(later, removeAt(current)) }
        val shifted = (waiting - current).mapKeys { (i, _) -> if (i in current + 1..later) i - 1 else i }
        val left = Waiting(again.wrongs, again.putBack, again.typed, again.cuts, again.textChecked, again.warned, tries, spent)
        return asking(current, moved, shifted + (later to left))
    }

    /** The test [index] of [tests] asked, where its [waiting] entry left it, else from its start. */
    private fun asking(index: Int, tests: List<AskedTest>, waiting: Map<Int, Waiting>): TrainingRun {
        val back = waiting[index]
        return TrainingRun(
            tests = tests,
            current = index,
            wrongs = back?.wrongs.orEmpty(),
            putBack = back?.putBack.orEmpty(),
            typed = back?.typed,
            cuts = back?.cuts ?: 0,
            textChecked = back?.textChecked ?: false,
            warned = back?.warned ?: false,
            waiting = waiting,
        )
    }

    /**
     * Asks [test] in place of the test being asked, unanswered and not missed yet; its answer
     * counts as the other's would. A right answer on its way to the next test is not replaced.
     */
    fun replace(test: AskedTest): TrainingRun {
        if (finished || pickedRight || looking != null) return this
        return copy(tests = tests.toMutableList().also { it[current] = test }, picked = null, wrongs = emptyList(), putBack = emptyList(), typed = null, cuts = 0, hint = null, textChecked = false, warned = false, waiting = waiting - current)
    }

    /**
     * Looks back at the done test [index], or comes back to the one being asked when [index] is
     * it. A right answer on its way to the next test is not interrupted.
     */
    fun lookAt(index: Int): TrainingRun = when {
        finished || movesOn -> this
        index == current -> copy(looking = null)
        index in 0 until current -> copy(looking = index)
        else -> this
    }

    companion object {
        /** How many misses of the same test offer to step back a level. */
        const val MISSES_TO_STEP_BACK = 3

        /** How many tests later a missed test is asked again, when that many are left. */
        const val MISSED_MOVES_AHEAD = 2

        private const val MINUTE_MS = 60_000L

        /** How long one test at [level] is worked on before the level below is offered; null where time does not offer it. */
        fun timeToStepBack(level: PassageLevel): Long? = when (level) {
            PassageLevel.FOUR -> 5 * MINUTE_MS
            PassageLevel.FIVE -> 10 * MINUTE_MS
            else -> null
        }

        /**
         * A new order for what [test] offers, drawn by [random]: never the order it had, and the
         * right option never where it stood, when there is more than one thing to move.
         */
        fun newOrder(test: AskedTest, random: Random): List<Int> {
            val count = test.offered
            val same = List(count) { it }
            if (count < 2) return same
            while (true) {
                val order = same.shuffled(random)
                if (order == same) continue
                if (test.gaps == null && order.indexOf(test.right) == test.right) continue
                return order
            }
        }

        /** How many characters [after] holds that [before] did not, where the two differ. */
        fun insertedAtOnce(before: String, after: String): Int {
            val prefix = before.commonPrefixWith(after).length
            val suffix = before.drop(prefix).commonSuffixWith(after.drop(prefix)).length
            return after.length - prefix - suffix
        }
    }
}
