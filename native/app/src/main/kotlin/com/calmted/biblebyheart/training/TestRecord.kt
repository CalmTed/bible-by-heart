package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.TestErrorKind
import com.calmted.biblebyheart.data.TestTry
import com.calmted.biblebyheart.data.WrongWord

/** How a finished test goes into the history, with every wrong answer given to it. */
object TestRecord {
    /**
     * The history entry [id] of [test], asked in session [sessionId], after its [tries], each
     * answer in [wrongs] one error; a [steppedBack] test ends with one more, the step back to the
     * level below. Words are counted from the passage's start.
     */
    fun of(
        id: String,
        sessionId: String,
        test: AskedTest,
        wrongs: List<Answer>,
        tries: List<TestTry>,
        steppedBack: Boolean = false,
    ): HistoryEntry {
        val kinds = wrongs.map { kindOf(test, it) } + listOfNotNull(TestErrorKind.LEVEL_DOWN.takeIf { steppedBack })
        return HistoryEntry(
            id = id,
            createdAt = tries.lastOrNull()?.finishedAt ?: 0L,
            sessionId = sessionId,
            passageId = test.planned.passageId,
            level = test.planned.level,
            tries = tries,
            question = test.planned.question,
            errorCount = kinds.size,
            errorKinds = kinds,
            wrongAddresses = wrongs.mapNotNull { addressOf(test, it) },
            wrongPassageIds = wrongs.mapNotNull { passageOf(test, it) },
            wrongWords = wrongs.mapNotNull { wordOf(test, it) },
        )
    }

    private fun kindOf(test: AskedTest, answer: Answer): TestErrorKind = when (answer) {
        is Answer.Option -> if (test.choosesText) TestErrorKind.WRONG_TEXT_FOR_ADDRESS else TestErrorKind.WRONG_ADDRESS_FOR_TEXT
        is Answer.At -> TestErrorKind.WRONG_ADDRESS_FOR_TEXT
        is Answer.Found -> TestErrorKind.WRONG_TEXT_FOR_ADDRESS
        is Answer.Word, is Answer.Taken, is Answer.Typed -> TestErrorKind.WRONG_WORD
        is Answer.Pasted -> TestErrorKind.MORE_THAN_ONE_CHARACTER
    }

    private fun addressOf(test: AskedTest, answer: Answer): Address? = when (answer) {
        is Answer.At -> answer.address
        is Answer.Option -> if (test.choosesText) null else test.planned.question.addressOptions.getOrNull(answer.index)
        else -> null
    }

    private fun passageOf(test: AskedTest, answer: Answer): String? = when (answer) {
        is Answer.Found -> answer.passageId
        is Answer.Option -> if (test.choosesText) test.planned.question.passageOptionIds.getOrNull(answer.index) else null
        else -> null
    }

    /** The passage's word a wrong word stands in place of, and the word given there. */
    private fun wordOf(test: AskedTest, answer: Answer): WrongWord? {
        val typing = test.typing
        return when (answer) {
            is Answer.Word -> test.gaps?.let { gaps ->
                gaps.order.getOrNull(answer.gap)?.let { WrongWord(it, gaps.words.getOrNull(answer.word).orEmpty()) }
            }
            is Answer.Taken -> typing?.let { WrongWord(it.firstWord + it.at(answer.typed), answer.word) }
            is Answer.Typed -> typing?.wrongWord(answer.text)?.let { WrongWord(typing.firstWord + it.index, it.typed.orEmpty()) }
            else -> null
        }
    }
}
