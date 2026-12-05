package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.address.Numbering
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.text.PassageText

/**
 * Level 1, first kind: the person reads the passage and picks its address among
 * [TestRules.OPTION_COUNT] addresses.
 *
 * The wrong addresses come, by chance, from addresses the person mistook for this passage
 * before, from other passages of the same length in the same book or chapter, and otherwise
 * from an address made up near this one. Once the passage has a perfect run, the test may show
 * only a part of it.
 */
object Level10Generator {
    private const val MISTAKEN_CHANCE = 0.5
    private const val NEIGHBOUR_CHANCE = 0.4

    fun create(input: TestInput, passage: Passage): PlannedTest {
        val numbering = Numbering.of(passage.translationId)
        val verseCount = passage.address.verseCount(numbering)

        // Only an address mistaken exactly once becomes a decoy: one mistaken again and again
        // is left out.
        val mistaken = input.history.filter { it.passageId == passage.id }.flatMap { it.wrongAddresses }
        var mistakenOptions = mistaken.filter { address -> mistaken.count { it == address } == 1 }

        val neighbours = input.passages
            .filter {
                it.address.verseCount(Numbering.of(it.translationId)) == verseCount &&
                    (it.address.book == passage.address.book || it.address.startChapter == passage.address.startChapter)
            }
            .map { it.address }
        var neighbourOptions = neighbours.filter { it !in mistakenOptions && it != passage.address }

        val mistakenChance = if (mistaken.isNotEmpty()) MISTAKEN_CHANCE else 0.0
        val neighbourChance = if (neighbours.isNotEmpty()) mistakenChance + NEIGHBOUR_CHANCE else 0.0

        val options = mutableListOf(passage.address)
        repeat(TestRules.OPTION_COUNT - 1) {
            if (input.random.nextDouble() < mistakenChance && mistakenOptions.isNotEmpty()) {
                val picked = mistakenOptions.random(input.random)
                options += picked
                mistakenOptions = mistakenOptions.filter { it != picked }
            } else if (input.random.nextDouble() < neighbourChance && neighbourOptions.isNotEmpty()) {
                val picked = neighbourOptions.random(input.random)
                options += picked
                neighbourOptions = neighbourOptions.filter { it != picked }
            } else {
                options += madeUpAddress(input, passage.address, verseCount, numbering, options + mistakenOptions + neighbourOptions)
            }
        }

        return PlannedTest(
            passageId = passage.id,
            level = TestLevel.L10,
            question = TestQuestion(
                addressOptions = options.shuffled(input.random),
                sentences = partToAsk(input, passage),
            ),
        )
    }

    /**
     * A run of sentences that never starts with the first one, or null for the whole passage:
     * always before a perfect run, for a one-sentence text or a part too short to ask, and
     * otherwise half of the time.
     */
    private fun partToAsk(input: TestInput, passage: Passage): IntRange? {
        val sentences = PassageText.sentences(input.textOf(passage))
        val start = input.between(1, if (sentences.size > 1) sentences.size - 1 else 1)
        val end = input.between(start + 1, maxOf(start + 1, sentences.size - 1))
        val whole = PerfectRun.of(input.history, passage) == 0 ||
            sentences.size < 2 ||
            PassageText.joinSentences(sentences.subList(start, end)).length < TestRules.MIN_SENTENCE_LENGTH ||
            input.coin()
        return if (whole) null else start until end
    }

    /**
     * An address that exists in [numbering], spans about as much as [target] and is none of
     * [except]: most often in the same book, sometimes a book either side, sometimes anywhere.
     */
    private fun madeUpAddress(
        input: TestInput,
        target: Address,
        verseCount: Int,
        numbering: Numbering,
        except: List<Address>,
    ): Address {
        while (true) {
            val candidate = addressLike(input, target, verseCount, numbering)
            if (candidate !in except) return candidate
        }
    }

    private fun addressLike(input: TestInput, target: Address, verseCount: Int, numbering: Numbering): Address {
        val book = listOf(
            if (target.book > 0) target.book - 1 else target.book,
            target.book,
            target.book,
            target.book,
            if (target.book < Address.BOOK_COUNT - 1) target.book + 1 else target.book,
            input.between(0, Address.BOOK_COUNT - 1),
        ).random(input.random)
        val chapterCount = numbering.chapterCount(book)
        val startChapter = input.between(1, chapterCount)
        val targetEndChapter = target.endChapter
        val endChapter = if (targetEndChapter == null || targetEndChapter == target.startChapter) {
            startChapter
        } else {
            startChapter + minOf(targetEndChapter - target.startChapter, chapterCount - startChapter)
        }
        val startVerse = input.between(1, numbering.lastVerse(book, startChapter))
        val endVerse = when {
            target.endVerse == null -> startVerse
            startChapter == endChapter -> minOf(numbering.lastVerse(book, startChapter), startVerse + verseCount)
            else -> input.between(1, minOf(numbering.lastVerse(book, endChapter), verseCount))
        }
        val single = endChapter == startChapter && endVerse <= startVerse
        return if (single) Address(book, startChapter, startVerse) else Address(book, startChapter, startVerse, endChapter, endVerse)
    }
}
