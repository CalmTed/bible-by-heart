package com.calmted.biblebyheart

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The interface states what is and what happens. It never urges ("don't forget", "let's",
 * «давай»), never speaks of the app's own acts ("we send", «отримую»), and
 * never gives the person a gender («ти просив», «радий»). Plain instructions for the next step
 * ("Tap the first verse") stay, and so do «Спробуй пізніше» ("Try again later") and «Забув
 * пароль?», which Fedir chose.
 */
class LanguageRuleTest {
    @Test
    fun noStringBreaksTheLanguageRule() {
        val texts = StringFiles.all()
        assertTrue("the strings were not found", texts.size > 500)
        assertEquals(emptyList<Pair<String, String>>(), texts.filter { breaksRule(it.second) })
    }

    @Test
    fun aStringThatBreaksTheRuleIsCaught() {
        listOf(
            "We send a link to it.",
            "Remind you to train?",
            "Don\\'t forget to train Bible verses!",
            "Let’s keep up the good work!",
            "Ти просив посилання менш ніж годину тому.",
            "Перевір, що ти ввів.",
            "Ти увійшов.",
            "Радий, що ти тут.",
            "Надішлемо на нього посилання.",
            "Отримую текст.",
            "Давай повторимо.",
        ).forEach { assertTrue(it, breaksRule(it)) }
        listOf(
            "Try again",
            "The filters could not be loaded. Try again later.",
            "Не вдалося зберегти уривок. Спробуй пізніше.",
            "Забув пароль?",
            "Спробувати знову",
            "Можна спробувати ще раз.",
            "Tap the first verse.",
            "Рівень %1\$d готовий ›",
            "Ще не тренувався",
            "Your passages are safe",
        ).forEach { assertTrue(it, !breaksRule(it)) }
    }

    private fun breaksRule(text: String): Boolean {
        val lower = text.lowercase().replace("\\'", "'").replace('’', '\'')
        return BANNED.any { it.containsMatchIn(lower) }
    }

    private companion object {
        val BANNED = listOf(
            // Urging.
            Regex("""\bbefore you try\b"""),
            Regex("""\bdon't forget\b"""),
            Regex("""\blet's\b|\blet me\b"""),
            Regex("""\byou should\b"""),
            Regex("""\bremind you\b"""),
            Regex("""(?<!\p{L})(давай|не забувай|не забудь|продовжуй|тобі варто)(?!\p{L})"""),
            // The app speaking of itself.
            Regex("""\bwe\b|\bi will\b|\bi'll\b"""),
            Regex("""(?<!\p{L})(покажу|надішлемо|отримую|надсилаю|ми )"""),
            // A gender for the person: «ти» with a past tense, and words that carry one.
            Regex("""(?<!\p{L})ти\s+\p{L}+(в|ла)(?!\p{L})"""),
            Regex("""(?<!\p{L})(забула|радий|рада|готовий повторити|зосередженим|послідовним)(?!\p{L})"""),
        )
    }
}
