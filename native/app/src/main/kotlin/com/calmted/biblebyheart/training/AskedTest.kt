package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.text.PassageText

/**
 * A planned test as the training screen shows it: the [prompt] on top, the [options] to choose
 * from at the bottom, and which of them is the [right] one.
 */
data class AskedTest(
    val planned: PlannedTest,
    val prompt: String,
    val options: List<String>,
    val right: Int,
) {
    val rightOption: String
        get() = options[right]

    companion object {
        /**
         * Level 1's first kind for [passage], whose text is [text]: the asked part of the text,
         * and the addresses to choose from with the books named in [language].
         */
        fun addressOf(planned: PlannedTest, passage: Passage, text: String, language: BookNameLanguage): AskedTest {
            val addresses = planned.question.addressOptions
            require(passage.address in addresses) { "The passage's address is not among the options" }
            return AskedTest(
                planned,
                prompt = PassageText.rangeDisplayText(text, planned.question.sentences),
                options = addresses.map { it.format(language) },
                right = addresses.indexOf(passage.address),
            )
        }
    }
}
