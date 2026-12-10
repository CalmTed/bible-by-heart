package com.calmted.biblebyheart

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PrivacyPolicyLanguageTest {
    private fun privacyUrl(file: File): String =
        StringFiles.texts(file.readText()).single { it.first == "settings_privacy_url" }.second

    @Test
    fun eachInterfaceLanguageOpensThePolicyPageInItsLanguage() {
        val (english, ukrainian) = StringFiles.FILES.map(::privacyUrl)
        assertEquals("https://biblebyheart.app/static/bible-by-heart-privacy-policy.html", english)
        assertEquals("https://biblebyheart.app/static/bible-by-heart-privacy-policy-uk.html", ukrainian)
    }

    @Test
    fun thePagesTheAppLinksExistInTheApiStaticFolder() {
        val static = File("../../../bbh-api/static")
        if (!static.isDirectory) return
        StringFiles.FILES.map(::privacyUrl).forEach { url ->
            val page = File(static, url.substringAfterLast('/'))
            assertTrue("$url has no page in bbh-api", page.isFile)
        }
    }
}
