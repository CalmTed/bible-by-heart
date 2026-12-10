package com.calmted.biblebyheart

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The interface language is chosen in the app, so a phone in any language gets every language's
 * strings from the store. Play cuts a bundle into one piece per language and installs only the
 * phone's own unless the bundle says otherwise.
 */
class StoreLanguagesTest {
    @Test
    fun theStoreBundleKeepsEveryLanguageInTheBaseApk() {
        val build = File("build.gradle.kts").readText()
        assertTrue("the bundle splits by language", LANGUAGE_NOT_SPLIT.containsMatchIn(build))
    }

    @Test
    fun aBundleThatSplitsByLanguageIsCaught() {
        assertTrue(!LANGUAGE_NOT_SPLIT.containsMatchIn("bundle {\n    language {\n        enableSplit = true\n    }\n}"))
        assertTrue(!LANGUAGE_NOT_SPLIT.containsMatchIn("android {\n    namespace = \"x\"\n}"))
    }

    private companion object {
        val LANGUAGE_NOT_SPLIT = Regex("""bundle\s*\{\s*(?://[^\n]*\s*)*language\s*\{\s*enableSplit\s*=\s*false\s*}""")
    }
}
