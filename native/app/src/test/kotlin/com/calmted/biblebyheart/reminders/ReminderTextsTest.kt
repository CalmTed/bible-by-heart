package com.calmted.biblebyheart.reminders

import com.calmted.biblebyheart.StringFiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** A reminder shows a title with the body at the same place in the other list. */
class ReminderTextsTest {
    @Test
    fun everyReminderTitleHasItsBodyInEachLanguage() {
        StringFiles.FILES.forEach { file ->
            val texts = StringFiles.texts(file.readText())
            val titles = texts.count { it.first == "reminder_titles" }
            assertTrue("$file has no reminder titles", titles > 0)
            assertEquals("$file", titles, texts.count { it.first == "reminder_bodies" })
        }
    }
}
