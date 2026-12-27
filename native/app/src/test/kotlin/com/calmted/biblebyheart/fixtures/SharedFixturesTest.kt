package com.calmted.biblebyheart.fixtures

import com.calmted.biblebyheart.account.AccountName
import com.calmted.biblebyheart.account.AccountSummary
import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.AppSchema
import com.calmted.biblebyheart.data.HistoryJson
import com.calmted.biblebyheart.data.TestErrorKind
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.data.TestTry
import com.calmted.biblebyheart.data.WrongWord
import com.calmted.biblebyheart.json.JsonArray
import com.calmted.biblebyheart.json.JsonBoolean
import com.calmted.biblebyheart.json.JsonDecimal
import com.calmted.biblebyheart.json.JsonInteger
import com.calmted.biblebyheart.json.JsonString
import com.calmted.biblebyheart.json.JsonValue
import com.calmted.biblebyheart.stats.shownDuration
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Writes the cases of the rules both apps share into `fixtures/` at the repo root, where the
 * iPhone app's tests read them. A file that no longer matches what the rules give here is
 * rewritten and the test fails, so a rule changed on Android reaches the Swift tests and the
 * change shows in the diff.
 */
class SharedFixturesTest {
    private val folder = File("../../fixtures")

    @Test
    fun everyFixtureFileHoldsWhatTheRulesGiveNow() {
        val stale = fixtures().filter { (name, cases) -> FixtureFile(folder, name).writeIfChanged(cases) }.keys
        assertTrue("rewritten, run the tests again and commit them: $stale", stale.isEmpty())
    }

    private fun fixtures(): Map<String, List<JsonValue>> = mapOf(
        "random" to randomCases(),
        "durations" to durationCases(),
        "account-names" to accountNameCases(),
        "schema" to schemaCases(),
        "history-json" to historyJsonCases(),
        "addresses" to AddressFixtures.cases(),
        "book-titles" to AddressFixtures.titleCases(),
        "passage-text" to PassageTextFixtures.cases(),
        "translations" to TranslationFixtures.cases(),
        "esv-allowance" to TranslationFixtures.esvCases(),
        "suggestion-topics" to SuggestionFixtures.topicCases(),
        "generators" to TrainingFixtures.generatorCases(),
        "test-days" to TestDayFixtures.cases(),
        "spaced-gaps" to TrainingFixtures.spacedGapCases(),
        "daily-mix" to TrainingFixtures.dailyMixCases(),
        "level-rise" to LevelRiseFixtures.cases(),
        "days-forms" to DaysFormFixtures.cases(),
        "easter" to EasterFixtures.cases(),
        "home-messages" to HomeMessageFixtures.cases(),
        "statistics-days" to StatisticsFixtures.cases(),
        "sync-sum" to SyncSumFixtures.cases(),
        "sync-join" to SyncJoinFixtures.cases(),
        "sync-wire" to SyncWireFixtures.cases(),
        "reminder-times" to ReminderTimeFixtures.cases(),
    )

    /** Kotlin's seeded random, call by call, so the Swift twin draws the same numbers from a seed. */
    private fun randomCases(): List<JsonValue> {
        val intSeeds = listOf(0, 1, 3, 5, 7, 42, 12345, -1, -7, Int.MAX_VALUE, Int.MIN_VALUE)
        val longSeeds = listOf(0L, 2L, -3L, 1L shl 40, Long.MIN_VALUE, 0x123456789ABCDEFL)
        val ints = intSeeds.map { seed -> randomCase("int", seed.toLong(), Random(seed)) }
        val longs = longSeeds.map { seed -> randomCase("long", seed, Random(seed)) }
        return ints + longs
    }

    private fun randomCase(kind: String, seed: Long, random: Random): JsonValue {
        val bounds = listOf(1, 2, 3, 7, 10, 16, 100, 1000, 1 shl 20, 1_000_000_007, Int.MAX_VALUE)
        return obj(
            "seedKind" to JsonString(kind),
            "seed" to JsonInteger(seed),
            "ints" to ints(List(8) { random.nextInt() }),
            "below" to JsonArray(
                bounds.map { bound -> obj("until" to JsonInteger(bound.toLong()), "value" to JsonInteger(random.nextInt(bound).toLong())) },
            ),
            "between" to JsonArray(
                listOf(-5 to 5, 0 to 1, 3 to 9, Int.MIN_VALUE to Int.MAX_VALUE, -1_000 to 0).map { (from, until) ->
                    obj(
                        "from" to JsonInteger(from.toLong()),
                        "until" to JsonInteger(until.toLong()),
                        "value" to JsonInteger(random.nextInt(from, until).toLong()),
                    )
                },
            ),
            "doubles" to JsonArray(List(5) { JsonDecimal(random.nextDouble()) }),
            "floats" to JsonArray(List(5) { JsonDecimal(random.nextFloat().toDouble()) }),
            "booleans" to JsonArray(List(8) { JsonBoolean(random.nextBoolean()) }),
            "shuffled" to ints((0 until 10).toList().shuffled(random)),
            "picked" to JsonInteger(listOf(10, 20, 30, 40, 50).random(random).toLong()),
        )
    }

    /** How an account is shown: its name, the letter in its picture, its half-hidden email, and the name as it is sent. */
    private fun accountNameCases(): List<JsonValue> = listOf(
        listOf("", "asadov", "asadov@asd.asd"),
        listOf("Анна Марія", "anna2", "anna.maria.k@gmail.com"),
        listOf("  Оля  ", "olya", "ol@ukr.net"),
        listOf("   ", "ann", "a@b.c"),
        listOf("", "", "reader@example.com"),
        listOf("", "", "@example.com"),
        listOf("", "", "reader"),
        listOf("", "", ""),
        listOf("«2 Іван»", "ivan", "abc@a-very-long-domain-of-a-school.example.org"),
        listOf("", "", "7up@twenty-four-letters.info"),
        listOf("їжак", "x", "x@y@example.com"),
        listOf("ab", "abc", "a@b.c"),
        listOf("a".repeat(50), "abc", "a@b.c"),
        listOf("a".repeat(51), "abc", "a@b.c"),
        listOf("Anna\nB", "abc", "a@b.c"),
    ).map { (title, userName, email) ->
        val shown = AccountSummary(AccountName.of(title, userName), email)
        obj(
            "title" to JsonString(title),
            "userName" to JsonString(userName),
            "email" to JsonString(email),
            "name" to JsonString(shown.userName),
            "shownName" to str(shown.shownName),
            "initial" to JsonString(shown.initial),
            "hiddenEmail" to JsonString(shown.hiddenEmail),
            "clean" to str(AccountName.clean(title)),
        )
    }

    /** How a duration is split for display: under a minute seconds, then minutes, from an hour on hours. */
    private fun durationCases(): List<JsonValue> = listOf(
        0L, -5_000L, 44_400L, 44_500L, 59_499L, 59_500L, 65_000L, 730_000L, 3_599_499L, 3_599_500L,
        3_725_000L, 7_529_000L, 7_530_000L, 7_180_000L, 451_800_000L,
    ).map { ms ->
        val shown = shownDuration(ms)
        obj(
            "ms" to JsonInteger(ms),
            "hours" to JsonInteger(shown.hours),
            "minutes" to JsonInteger(shown.minutes),
            "seconds" to JsonInteger(shown.seconds),
        )
    }

    /**
     * The app database's migrations in order, each statement with its runs of white space made one
     * space, so both apps build the same tables and a backup made on one opens on the other.
     */
    private fun schemaCases(): List<JsonValue> = AppSchema.schema.migrations.mapIndexed { index, migration ->
        obj(
            "version" to JsonInteger(index + 1L),
            "statements" to JsonArray(migration.statements.map { JsonString(it.trim().replace(Regex("\\s+"), " ")) }),
        )
    }

    /** The stored text of a test's lists, as each is written; the iPhone app reads and writes the same text. */
    private fun historyJsonCases(): List<JsonValue> {
        val john316 = Address(42, 3, 16)
        val psalm23 = Address(18, 23, 1, 23, 6)
        fun case(kind: String, text: String) = obj("kind" to JsonString(kind), "text" to JsonString(text))
        return listOf(
            case("tries", HistoryJson.tries(emptyList())),
            case("tries", HistoryJson.tries(listOf(TestTry(1_700_000_000_000, 1_700_000_004_321), TestTry(5, 6)))),
            case("question", HistoryJson.question(TestQuestion())),
            case(
                "question",
                HistoryJson.question(
                    TestQuestion(
                        addressOptions = listOf(john316, psalm23),
                        passageOptionIds = listOf("p1", "p2"),
                        missingWords = listOf(0, 4, 7),
                        showsAddress = false,
                        sentences = 1..2,
                    ),
                ),
            ),
            case("question", HistoryJson.question(TestQuestion(showsAddress = true, sentences = 0..0))),
            case("errorKinds", HistoryJson.errorKinds(TestErrorKind.entries)),
            case("addresses", HistoryJson.addresses(listOf(psalm23, john316))),
            case("ids", HistoryJson.ids(listOf("a", "b,c", "\u0456\""))),
            case("wrongWords", HistoryJson.wrongWords(listOf(WrongWord(0, "Бо"), WrongWord(3, "\"світ\""), WrongWord(12, "")))),
        )
    }
}
