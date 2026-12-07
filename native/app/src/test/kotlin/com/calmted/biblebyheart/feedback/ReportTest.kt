package com.calmted.biblebyheart.feedback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class ReportTest {
    private fun write(
        text: String = "The level screen froze",
        screen: String = "home",
        appVersion: String = "0.3.19",
        androidVersion: String = "16",
        email: String? = null,
    ) = Report.write(text, email, screen, appVersion, androidVersion, now = 42)

    @Test
    fun aReportKeepsItsTrimmedTextAndWhereItWasWritten() {
        val report = write(text = "  The level screen froze\n")
        assertEquals("The level screen froze", report.text)
        assertEquals("home", report.screen)
        assertEquals("0.3.19", report.appVersion)
        assertEquals("16", report.androidVersion)
        assertEquals(42L, report.createdAt)
    }

    @Test
    fun aReportCarriesNoEmailUnlessOneIsGiven() {
        assertNull(write().email)
        assertEquals("someone@example.com", write(email = " someone@example.com\n").email)
    }

    @Test
    fun anEmailTheApiWouldRefuseIsNotAReport() {
        for (email in listOf("", "someone", "someone@", "@example.com", "some one@example.com", "a@b.c", "a@b..com", "ім'я@приклад.укр")) {
            assertThrows(email, IllegalArgumentException::class.java) { write(email = email) }
        }
        val longest = "a".repeat(64) + "@" + "b".repeat(Report.EMAIL_MAX - 69) + ".com"
        assertEquals(Report.EMAIL_MAX, write(email = longest).email?.length)
        assertThrows(IllegalArgumentException::class.java) { write(email = "a$longest") }
        assertEquals("o'brien+bbh@mail.example.com", write(email = "o'brien+bbh@mail.example.com").email)
    }

    @Test
    fun everyReportHasItsOwnUuid() {
        val first = write()
        val second = write()
        assertNotEquals(first.id, second.id)
        assertEquals(36, first.id.length)
    }

    @Test
    fun anEmptyOrTooLongTextIsNotAReport() {
        assertThrows(IllegalArgumentException::class.java) { write(text = " \n ") }
        assertThrows(IllegalArgumentException::class.java) { write(text = "a".repeat(Report.TEXT_MAX + 1)) }
        assertEquals(Report.TEXT_MAX, write(text = "я".repeat(Report.TEXT_MAX)).text.length)
    }

    @Test
    fun theScreenIsAPlainName() {
        assertThrows(IllegalArgumentException::class.java) { write(screen = "home screen") }
        assertThrows(IllegalArgumentException::class.java) { write(screen = "") }
        assertEquals("onboarding.picker", write(screen = "onboarding.picker").screen)
    }

    @Test
    fun versionsAreCutToWhatTheApiReads() {
        val report = write(appVersion = "0.3.19 (debug)", androidVersion = "8.1.0 Go edition, long name")
        assertEquals("0.3.19debug", report.appVersion)
        assertEquals("8.1.0Goeditionlo", report.androidVersion)
        assertEquals("0.3.19+build-1", write(appVersion = "0.3.19+build-1").appVersion)
    }

    @Test
    fun aVersionWithNothingReadableIsSentAsUnknown() {
        val report = write(appVersion = "", androidVersion = "Вишня")
        assertEquals(Report.UNKNOWN_VERSION, report.appVersion)
        assertEquals(Report.UNKNOWN_VERSION, report.androidVersion)
    }
}
