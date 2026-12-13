package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.data.MigrationHarness.newFile
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.TaskExecutor
import com.calmted.biblebyheart.translations.TranslationText
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneOffset
import java.util.concurrent.Executor

/** A planned training asks the text to learn, whether the passage holds its text or the phone keeps it. */
class TextsToLearnDeviceTest {
    private val inline = TaskExecutor(Executor { it.run() }) { it.run() }
    private val john = Address(book = 42, startChapter = 3, startVerse = 16)

    private fun asked(translationId: String, text: String, kept: String?): String {
        val storage = Storage(newFile("to-learn-$translationId"), inline) { 1L }
        var result: Result<String>? = null
        storage.run({ parts ->
            parts.passages.save(
                Passage("p", 1L, createdAt = 1L, translationId = translationId, address = john, text = text, level = PassageLevel.FIVE, maxLevel = PassageLevel.FIVE),
            )
            kept?.let { parts.passageTexts.keep(translationId, john, it) }
            val test = TrainingPlan.load(parts, BookNameLanguage.ENGLISH, 1L, ZoneOffset.UTC, listOf("p")).tests.first()
            test.typing?.text.orEmpty()
        }) { result = it }
        return result!!.getOrThrow()
    }

    @Test
    fun aQuoteMarkWithNoPairIsNotAsked() {
        assertEquals("For God so loved the world.", asked("eng-kjv", "\"For God so loved the world.", kept = null))
        assertEquals("For God so loved the world.", asked(TranslationText.ESV, "", kept = "\"For God so loved the world."))
    }
}
