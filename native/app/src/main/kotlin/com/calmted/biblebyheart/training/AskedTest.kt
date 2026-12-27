package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.text.PassageText
import com.calmted.biblebyheart.translations.EsvCredit
import com.calmted.biblebyheart.translations.OwnText

/**
 * A planned test as the training screen shows it: the [prompt] on top, the [options] to choose
 * from at the bottom, which of them is the [right] one, and where the passage stands in its levels.
 * A test answered in the address picker has its [place]; its one option is the right address.
 * A test answered by typing a passage's first words has its [firstWords]; its one option is the
 * start of the right passage. A test answered by putting missing words back has its [gaps], and
 * its [place] to name the address once they are all back. A test answered by typing the passage
 * has its [typing]; its one option is the address, and its [place] when the address is asked
 * after the text instead of given. Once it is done it shows the [whole] text of its passage.
 */
data class AskedTest(
    val planned: PlannedTest,
    val prompt: String,
    val options: List<String>,
    val right: Int,
    val standing: LevelStanding,
    val whole: WholeText,
    val place: Place? = null,
    val firstWords: FirstWords? = null,
    val gaps: Gaps? = null,
    val typing: Typing? = null,
    /** Some text it shows is the ESV's, whose owner the screen names. */
    val showsEsv: Boolean = false,
) {
    /**
     * Where the passage is written, for a test answered in the address picker: its [address], the
     * picker's [translationId] (own text's for a passage in no listed translation), and the
     * [language] its addresses are shown in.
     */
    data class Place(val address: Address, val translationId: String, val language: BookNameLanguage)

    val rightOption: String
        get() = options[right]

    /** The answer is one of the [options], picked as it is. */
    val choosing: Boolean
        get() = place == null && firstWords == null && typing == null

    /** The options are passages' text and the prompt an address, not the other way round. */
    val choosesText: Boolean
        get() = planned.level == TestLevel.L11

    /** The missing pieces are phrases, the whole asked part put back in order. */
    val inOrder: Boolean
        get() = planned.level == TestLevel.L32

    /**
     * Whether [answer] is one this test takes: an option of a test with options, an address of one
     * with a [place], a passage its [firstWords] can find, a banked word of its [gaps].
     */
    fun takes(answer: Answer): Boolean = when (answer) {
        is Answer.Option -> choosing && answer.index in options.indices
        is Answer.At -> place != null
        is Answer.Found -> firstWords?.textOf(answer.passageId) != null
        is Answer.Word -> gaps != null && answer.word in gaps.missing
        is Answer.Taken -> typing != null && !typing.checked
        is Answer.Typed -> typing != null
        is Answer.Pasted -> typing != null
    }

    fun isRight(answer: Answer): Boolean = when (answer) {
        is Answer.Option -> answer.index == right
        is Answer.At -> answer.address == place?.address
        is Answer.Found -> answer.passageId == planned.passageId
        is Answer.Word -> gaps?.fits(answer.gap, answer.word) == true
        is Answer.Taken -> typing?.isRight(answer.typed, answer.word) == true
        is Answer.Typed -> typing?.done(answer.text) == true
        is Answer.Pasted -> false
    }

    /** The level the test is asked at. */
    val level: PassageLevel
        get() = planned.level.passageLevel

    /**
     * The test with what it offers in a new [order] (each new place gives the index it had): its
     * options, or the bank of its missing words. The planned question follows, so a saved session
     * is built again in the same order.
     */
    fun reordered(order: List<Int>): AskedTest {
        val question = planned.question
        fun <T> List<T>.inOrder(): List<T> = if (size == order.size) order.map { this[it] } else this
        val gaps = gaps
        return if (gaps != null) {
            copy(
                planned = planned.copy(question = question.copy(missingWords = question.missingWords.inOrder())),
                gaps = gaps.copy(missing = gaps.missing.inOrder()),
            )
        } else {
            copy(
                planned = planned.copy(
                    question = question.copy(
                        addressOptions = question.addressOptions.inOrder(),
                        passageOptionIds = question.passageOptionIds.inOrder(),
                    ),
                ),
                options = options.inOrder(),
                right = if (options.size == order.size) order.indexOf(right) else right,
            )
        }
    }

    /** How many things [reordered] puts in a new order: the bank's words, else the options. */
    val offered: Int
        get() = gaps?.missing?.size ?: options.size

    companion object {
        /**
         * Level 1's first kind for [passage], whose text is [text] and level [standing]: the asked
         * part of the text, and the addresses to choose from with the books named in [language].
         */
        fun addressOf(planned: PlannedTest, passage: Passage, text: String, language: BookNameLanguage, standing: LevelStanding): AskedTest {
            val addresses = planned.question.addressOptions
            require(passage.address in addresses) { "The passage's address is not among the options" }
            return AskedTest(
                planned,
                prompt = PassageText.rangeDisplayText(text, planned.question.sentences),
                options = addresses.map { it.format(language) },
                right = addresses.indexOf(passage.address),
                standing = standing,
                whole = WholeText.of(text, planned.question.sentences),
                showsEsv = EsvCredit.due(listOf(passage.translationId)),
            )
        }

        /**
         * Level 2's first kind for [passage], whose text is [text] and level [standing]: the asked
         * part of the text, to be placed in the address picker, with the addresses shown in [language].
         */
        fun placeOf(planned: PlannedTest, passage: Passage, text: String, language: BookNameLanguage, standing: LevelStanding): AskedTest =
            AskedTest(
                planned,
                prompt = PassageText.rangeDisplayText(text, planned.question.sentences),
                options = listOf(passage.address.format(language)),
                right = 0,
                standing = standing,
                whole = WholeText.of(text, planned.question.sentences),
                place = Place(passage.address, passage.translationId ?: OwnText.ID, language),
                showsEsv = EsvCredit.due(listOf(passage.translationId)),
            )

        /**
         * Level 3 for [passage], whose text is [text] and level [standing]: the whole text with the
         * planned words missing, or in its "in order" kind the planned phrases, to be put back, then placed in the address picker with the
         * addresses shown in [language].
         */
        fun gapsOf(planned: PlannedTest, passage: Passage, text: String, language: BookNameLanguage, standing: LevelStanding): AskedTest {
            val words = PassageText.words(text)
            val missing = planned.question.missingWords
            val gaps = if (planned.level == TestLevel.L32) {
                Gaps.ofPhrases(words, missing, Phrases.wordsOf(text, planned.question.sentences).last + 1)
            } else {
                Gaps(words, missing)
            }
            return placeOf(planned, passage, text, language, standing).copy(prompt = text, gaps = gaps)
        }

        /**
         * Level 4 or 5 for [passage], whose text is [text] and level [standing]: the planned part of
         * the text to type, under its address shown in [language], or from its first words with the
         * address picked once it is typed, and the sentences around the part. Level 5 checks the
         * typed text with the cuts its length earns.
         */
        fun typingOf(planned: PlannedTest, passage: Passage, text: String, language: BookNameLanguage, standing: LevelStanding): AskedTest {
            val range = planned.question.sentences
            val asked = PassageText.rangeText(text, range)
            // A part too short to start from its first words is asked under its address.
            val showsAddress = planned.question.showsAddress != false || PassageText.words(asked).size <= PassageText.FIRST_FEW_WORDS
            val placed = placeOf(planned, passage, text, language, standing)
            return placed.copy(
                prompt = passage.address.format(language),
                place = if (showsAddress) null else placed.place,
                typing = Typing(
                    asked,
                    start = if (showsAddress) "" else PassageText.firstWords(asked),
                    before = PassageText.contextBefore(text, range, TestRules.CONTEXT_SENTENCES)?.shownBefore().orEmpty(),
                    after = PassageText.contextAfter(text, range, TestRules.CONTEXT_SENTENCES)?.shownAfter().orEmpty(),
                    cuts = if (planned.level == TestLevel.L50) {
                        TestRules.CHECK_CUTS + maxOf(0, PassageText.sentences(asked).size - 2)
                    } else {
                        null
                    },
                    firstWord = range?.let { SentenceRuns.wordsBefore(PassageText.sentences(text), minOf(it.first, PassageText.sentences(text).size)) } ?: 0,
                ),
            )
        }

        /**
         * Level 2's second kind for [passage], whose level is [standing]: its address with the book
         * named in [language], to be found by typing its first words among the passages of
         * [library] in its own translation that have text, which [textOf] gives.
         */
        fun firstWordsOf(
            planned: PlannedTest,
            passage: Passage,
            library: List<Passage>,
            textOf: (Passage) -> String,
            language: BookNameLanguage,
            standing: LevelStanding,
        ): AskedTest {
            val found = library
                .filter { it.translationId == passage.translationId && !it.deleted }
                .map { FirstWords.Found(it.id, textOf(it)) }
                .filter { it.text.isNotEmpty() }
            val right = requireNotNull(found.firstOrNull { it.passageId == passage.id }) { "The passage has no text to find" }
            return AskedTest(
                planned,
                prompt = passage.address.format(language),
                options = listOf(FirstWords.shown(right.text)),
                right = 0,
                standing = standing,
                whole = WholeText.of(right.text, planned.question.sentences),
                firstWords = FirstWords(found),
                showsEsv = EsvCredit.due(listOf(passage.translationId)),
            )
        }

        /**
         * Level 1's second kind for [passage], whose level is [standing]: its address with the book
         * named in [language], and the text of each option among [library], whose text [textOf]
         * gives, to choose from.
         */
        fun textFor(
            planned: PlannedTest,
            passage: Passage,
            library: List<Passage>,
            textOf: (Passage) -> String,
            language: BookNameLanguage,
            standing: LevelStanding,
        ): AskedTest {
            val ids = planned.question.passageOptionIds
            require(passage.id in ids) { "The passage is not among the options" }
            val byId = library.associateBy { it.id }
            return AskedTest(
                planned,
                prompt = passage.address.format(language),
                options = ids.map { id ->
                    val option = requireNotNull(byId[id]) { "An option is not in the library" }
                    optionText(textOf(option), planned.question.sentences)
                },
                right = ids.indexOf(passage.id),
                standing = standing,
                whole = WholeText.of(textOf(passage), optionRange(textOf(passage), planned.question.sentences)),
                showsEsv = EsvCredit.due(ids.map { byId[it]?.translationId }),
            )
        }

        /**
         * The sentences of [text] an option shows: the planned [range], pulled back to what a
         * shorter text has; null, all of them, when that part is too short to tell passages apart.
         */
        private fun optionRange(text: String, range: IntRange?): IntRange? {
            if (range == null) return null
            val sentences = PassageText.sentences(text)
            val start = when {
                sentences.size > range.first -> range.first
                sentences.size > 1 && range.first > 0 -> 1
                else -> 0
            }
            val end = maxOf(start, minOf(range.last + 1, sentences.size))
            val part = PassageText.joinSentences(sentences.subList(start, end))
            return if (part.length > TestRules.MIN_SENTENCE_LENGTH) start until end else null
        }

        /**
         * What an option shows of [text]: every option shows the same [range] of sentences (see
         * [optionRange]), cut with "..." past [TestRules.OPTION_TEXT_MAX_LENGTH] characters.
         */
        fun optionText(text: String, range: IntRange?): String {
            val shown = PassageText.rangeDisplayText(text, optionRange(text, range))
            if (shown.length < TestRules.OPTION_TEXT_MAX_LENGTH) return shown
            return shown.take(TestRules.OPTION_TEXT_MAX_LENGTH).trim().dropLast(1) + "..."
        }
    }
}
