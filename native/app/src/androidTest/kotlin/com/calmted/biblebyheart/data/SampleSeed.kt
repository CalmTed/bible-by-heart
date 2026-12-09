package com.calmted.biblebyheart.data

import android.database.sqlite.SQLiteDatabase
import com.calmted.biblebyheart.DeviceTestRunner
import com.calmted.biblebyheart.suggestions.SuggestionTexts
import com.calmted.biblebyheart.suggestions.Suggestions
import java.time.LocalDate
import java.time.ZoneId
import kotlin.random.Random
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Replaces the app's own state on the device it runs on with sample use: passages from the
 * suggestions with their bundled text, and history over the last months up to now, so the
 * screens that show history can be looked at with data. It lives only in the test APK, so no
 * release build carries it.
 *
 * Run by `scripts/emulator.ps1 seed <months> [translation]`, which runs it on the emulator
 * only. Arguments, given to the runner with `-e`: `months` (default 3) and `translation`
 * (default `ukr-turk`, one of [SuggestionTexts.TRANSLATIONS]).
 */
class SampleSeed {
    @Test
    fun seed() {
        val months = DeviceTestRunner.argument("months")?.toIntOrNull() ?: 3
        require(months in 1..120) { "months must be from 1 to 120" }
        val translationId = DeviceTestRunner.argument("translation") ?: "ukr-turk"
        require(translationId in SuggestionTexts.TRANSLATIONS) { "translation must be one of ${SuggestionTexts.TRANSLATIONS}" }

        val context = DeviceTestRunner.appContext
        val samples = sampleTexts(context.assets, translationId)
        val file = context.getDatabasePath(Storage.FILE_NAME)
        file.parentFile?.mkdirs()
        SQLiteDatabase.deleteDatabase(file)
        SQLiteDatabase.deleteDatabase(Database.snapshotFile(file))

        val zone = ZoneId.systemDefault()
        val now = System.currentTimeMillis()
        val today = LocalDate.now(zone)
        val first = today.minusMonths(months.toLong())
        var clock = now
        Database.open(file, AppSchema.schema).use { db ->
            val parts = Storage.Parts(db) { clock }
            // No old app's data is moved over the sample.
            parts.device.setOldAppMovedAt(now)
            val life = SampleHistory(
                parts, SampleHistory.Profile(1..2, testsPerSession = 10, trainChance = 0.8, newPassageEveryDays = 6, maxPassages = samples.size),
                zone, Random(now), translationId, { i -> samples[i] }, { clock = it },
            )
            var day = 0
            var date = first
            while (!date.isAfter(today)) {
                life.live(date, day, until = now)
                date = date.plusDays(1)
                day++
            }
            clock = now
            assertTrue("no training was written", life.entries > 0)
        }
    }

    /** The suggested passages that have text in [translationId], most popular first. */
    private fun sampleTexts(assets: android.content.res.AssetManager, translationId: String) =
        Suggestions.load(assets).let { suggestions ->
            val texts = SuggestionTexts.load(assets)
            val own = when {
                translationId.startsWith("eng") -> BookNameLanguage.ENGLISH
                translationId.startsWith("rus") -> BookNameLanguage.RUSSIAN
                else -> BookNameLanguage.UKRAINIAN
            }
            (listOf(own) + BookNameLanguage.entries).flatMap { suggestions.popular(it) }.distinctBy { it.id }.mapNotNull { passage ->
                val address = passage.addressIn(translationId) ?: return@mapNotNull null
                val text = texts.text(translationId, passage) ?: return@mapNotNull null
                address to text
            }
        }.also { require(it.size >= 3) { "too few suggested passages in $translationId" } }
}
