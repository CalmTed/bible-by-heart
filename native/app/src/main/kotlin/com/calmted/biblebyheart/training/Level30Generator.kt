package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.text.PassageText
import java.text.Collator

/**
 * Level 3: some words of the passage are missing and the person puts them back from a bank.
 *
 * Which words go missing grows with the perfect run. Before one, a few small islands of words;
 * after one, more of them, or most of the time in a passage of three or more sentences a whole
 * sentence or two. When the run is long enough to earn the next level, every word.
 * The missing word indexes are kept in the bank's order: alphabetical by the word.
 */
object Level30Generator {
    private const val SENTENCES_CHANCE = 0.7
    private const val MOST_NEIGHBOURS = 2

    fun create(input: TestInput, passage: Passage): PlannedTest {
        val words = PassageText.words(input.textOf(passage))
        // Sentences can split a word ("Hi.there"), so a count from them may pass the last word.
        val missing = if (words.isEmpty()) emptyList() else missingWords(input, passage, words).filter { it in words.indices }
        val collator = Collator.getInstance()
        return PlannedTest(
            passageId = passage.id,
            level = TestLevel.L30,
            question = TestQuestion(missingWords = missing.sortedWith(compareBy(collator) { words[it] })),
        )
    }

    private fun missingWords(input: TestInput, passage: Passage, words: List<String>): List<Int> {
        val run = PerfectRun.of(input.history, passage)
        if (run == TestRules.PERFECT_RUN_TO_LEVEL_UP) return words.indices.toList()
        val sentences = PassageText.sentences(input.textOf(passage))
        val errorWords = ErrorWords.of(input.history, passage.id)
        val asksSentences = sentences.size > 2 && run != 0 &&
            PassageText.joinSentences(sentences).length > TestRules.MIN_SENTENCE_LENGTH &&
            input.random.nextDouble() < SENTENCES_CHANCE
        return when {
            !asksSentences -> islands(input, words, errorWords, run)
            input.coin() -> weightedSentences(input, sentences, errorWords)
            else -> firstOrSecondSentence(input, sentences)
        }
    }

    /** One or two sentences in a row, leaning toward those with wrong words. */
    private fun weightedSentences(input: TestInput, sentences: List<String>, errorWords: List<ErrorWord>): List<Int> {
        val run = SentenceRuns.weighted(input, sentences, errorWords, minCount = 1) ?: return emptyList()
        val first = SentenceRuns.wordsBefore(sentences, run.first)
        val count = PassageText.words(PassageText.joinSentences(sentences.slice(run))).size
        return (first until first + count).toList()
    }

    /** The first or the second sentence, by chance. */
    private fun firstOrSecondSentence(input: TestInput, sentences: List<String>): List<Int> {
        val index = input.between(0, 1)
        val first = SentenceRuns.wordsBefore(sentences, index)
        return (first until first + PassageText.words(sentences[index]).size).toList()
    }

    /**
     * Small islands of words: a seed word with up to [MOST_NEIGHBOURS] words on each side. A
     * seed is, by chance, a word the person got wrong (half of the time, when there are any not
     * yet missing), a random word, or a random word with the words that look most like it in
     * place of its neighbours. More seeds after a perfect run.
     */
    private fun islands(input: TestInput, words: List<String>, errorWords: List<ErrorWord>, run: Int): List<Int> {
        val missing = mutableListOf<Int>()
        val seeds = if (run > 0) {
            input.between(1, maxOf(7, words.size / 20))
        } else {
            input.between(2, maxOf(3, words.size / 50))
        }
        repeat(seeds) {
            val after = input.between(0, MOST_NEIGHBOURS)
            val before = input.between(0, MOST_NEIGHBOURS)
            val island = when {
                errorWords.any { it.index !in missing } && input.coin() -> {
                    val seed = errorSeed(input, errorWords)
                    (seed - before)..(seed + after)
                }
                input.coin() -> {
                    val seed = input.between(0, words.size)
                    (seed - before)..(seed + after)
                }
                else -> lookAlikes(input, words, before + after)
            }
            missing += island.filter { it in words.indices && it !in missing }
        }
        return missing
    }

    /**
     * A wrong word drawn by a number up to the sum of all times wrong: the first word with at
     * least that many times wrong before it, or else the most often wrong one.
     */
    private fun errorSeed(input: TestInput, errorWords: List<ErrorWord>): Int {
        val drawn = input.between(0, errorWords.sumOf { it.times })
        var timesBefore = 0
        for (word in errorWords) {
            if (timesBefore >= drawn) return word.index
            timesBefore += word.times
        }
        return errorWords.first().index
    }

    /**
     * A random word and the [count] words that look most like it, but not the same. The draw
     * may fall one past the last word, and then the island is empty.
     */
    private fun lookAlikes(input: TestInput, words: List<String>, count: Int): List<Int> {
        val seed = input.between(0, words.size)
        val target = words.getOrNull(seed) ?: return emptyList()
        val alike = words.indices
            .map { it to PassageText.wordSimilarity(words[it], target) }
            .filter { it.second < 1.0 }
            .sortedByDescending { it.second }
            .take(count)
            .map { it.first }
        return listOf(seed) + alike
    }
}
