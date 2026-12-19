package com.calmted.biblebyheart.data

import android.database.sqlite.SQLiteDatabase
import com.calmted.biblebyheart.DeviceTestRunner
import com.calmted.biblebyheart.api.ApiClient
import com.calmted.biblebyheart.api.ApiHost
import com.calmted.biblebyheart.suggestions.SuggestionTexts
import com.calmted.biblebyheart.suggestions.Suggestions
import com.calmted.biblebyheart.translations.Fetched
import com.calmted.biblebyheart.translations.ShippedTranslations
import com.calmted.biblebyheart.translations.TranslationText
import java.time.LocalDate
import java.time.ZoneId
import kotlin.random.Random
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Replaces the app's own state on the device it runs on with sample use: passages from the
 * suggestions with their text from bbh-api (so the device needs the internet), and history over the last months up to now, so the
 * screens that show history can be looked at with data. It lives only in the test APK, so no
 * release build carries it.
 *
 * Run by `scripts/emulator.ps1 seed <months> [translation] [percent]`, which runs it on the emulator
 * only. Arguments, given to the runner with `-e`: `months` (default 3), `translation`
 * (default `ukr-turk`, any shipped translation but the ESV) and `percent`, the share of days
 * trained (default 80).
 */
class SampleSeed {
    @Test
    fun seed() {
        val months = DeviceTestRunner.argument("months")?.toIntOrNull() ?: 3
        require(months in 1..120) { "months must be from 1 to 120" }
        val percent = DeviceTestRunner.argument("percent")?.toIntOrNull() ?: 80
        require(percent in 1..100) { "percent must be from 1 to 100" }
        val translationId = DeviceTestRunner.argument("translation") ?: "ukr-turk"
        require(ShippedTranslations.of(translationId) != null && translationId != TranslationText.ESV) {
            "translation must be a shipped one but the ESV"
        }

        val context = DeviceTestRunner.appContext
        val samples = sampleTexts(context.assets, translationId, months * DAYS_A_MONTH / NEW_PASSAGE_EVERY_DAYS + SPARE)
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
                parts, SampleHistory.Profile(1..2, testsPerSession = 10, trainChance = percent / 100.0, newPassageEveryDays = NEW_PASSAGE_EVERY_DAYS, maxPassages = samples.size),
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

    /**
     * Up to [count] suggested passages that have text in [translationId], most popular first, their
     * text from bbh-api's suggestion texts, or address by address where those have none.
     */
    private fun sampleTexts(assets: android.content.res.AssetManager, translationId: String, count: Int) =
        Suggestions.load(assets).let { suggestions ->
            val own = when {
                translationId.startsWith("eng") -> BookNameLanguage.ENGLISH
                translationId.startsWith("rus") -> BookNameLanguage.RUSSIAN
                else -> BookNameLanguage.UKRAINIAN
            }
            val passages = (listOf(own) + BookNameLanguage.entries).flatMap { suggestions.popular(it) }
                .distinctBy { it.id }.filter { it.addressIn(translationId) != null }.take(count)
            val api = ApiClient(ApiHost.URL)
            val texts = SuggestionTexts(api).fetch(translationId, passages.map { it.id })
            val byAddress = TranslationText(api)
            passages.mapNotNull { passage ->
                val address = passage.addressIn(translationId) ?: return@mapNotNull null
                val text = (texts[passage.id] as? Fetched.Found)?.value?.text
                    ?: (byAddress.fetch(translationId, address) as? TranslationText.Answer.Text)?.text
                    ?: return@mapNotNull null
                address to text
            }
        }.also { require(it.size >= 3) { "too few suggested passages in $translationId" } }

    private companion object {
        const val NEW_PASSAGE_EVERY_DAYS = 6
        const val DAYS_A_MONTH = 31

        /** Passages beyond those the months take, for the first days' several. */
        const val SPARE = 10
    }
}
