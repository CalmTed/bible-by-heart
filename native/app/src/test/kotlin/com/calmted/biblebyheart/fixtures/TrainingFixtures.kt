package com.calmted.biblebyheart.fixtures

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestOutcome
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.data.TestTry
import com.calmted.biblebyheart.data.WrongWord
import com.calmted.biblebyheart.json.JsonArray
import com.calmted.biblebyheart.json.JsonDecimal
import com.calmted.biblebyheart.json.JsonInteger
import com.calmted.biblebyheart.json.JsonNull
import com.calmted.biblebyheart.json.JsonValue
import com.calmted.biblebyheart.training.DailyMix
import com.calmted.biblebyheart.training.GeneratorFixtures
import com.calmted.biblebyheart.training.Level10Generator
import com.calmted.biblebyheart.training.Level11Generator
import com.calmted.biblebyheart.training.Level20Generator
import com.calmted.biblebyheart.training.Level21Generator
import com.calmted.biblebyheart.training.Level30Generator
import com.calmted.biblebyheart.training.Level32Generator
import com.calmted.biblebyheart.training.Level40Generator
import com.calmted.biblebyheart.training.Level50Generator
import com.calmted.biblebyheart.training.PlannedTest
import com.calmted.biblebyheart.training.SpacedGap
import com.calmted.biblebyheart.training.TestInput
import com.calmted.biblebyheart.training.Turn
import com.calmted.biblebyheart.translations.ShippedTranslations
import java.time.LocalDate
import kotlin.random.Random

/** The tests the generators make from a seed, the rests a history gives, and a daily session's order. */
internal object TrainingFixtures {
    private val seeds = 0 until 15
    private val generators: Map<Int, (TestInput, Passage) -> PlannedTest> = linkedMapOf(
        10 to Level10Generator::create,
        11 to Level11Generator::create,
        20 to Level20Generator::create,
        21 to Level21Generator::create,
        30 to Level30Generator::create,
        32 to Level32Generator::create,
        40 to { input, passage -> Level40Generator.create(input, passage) },
        50 to Level50Generator::create,
    )

    /** Each scenario's library, history and passage asked, with what every generator makes of it for each seed. */
    fun generatorCases(): List<JsonValue> = scenarios().map { (name, scenario) ->
        val (passages, history, target) = scenario
        val asked = passages.first { it.id == target }
        val tests = generators.flatMap { (code, create) ->
            seeds.map { seed ->
                val test = create(TestInput(passages, history, { it.text }, Random(seed)), asked)
                obj(
                    "generator" to int(code),
                    "seed" to int(seed),
                    "level" to int(test.level.code),
                    "addressOptions" to addresses(test.question.addressOptions),
                    "passageOptionIds" to strings(test.question.passageOptionIds),
                    "sentences" to (test.question.sentences?.let { ints(listOf(it.first, it.last)) } ?: JsonNull),
                    "missingWords" to ints(test.question.missingWords),
                    "showsAddress" to (test.question.showsAddress?.let(::bool) ?: JsonNull),
                )
            }
        }
        obj(
            "name" to str(name),
            "passages" to JsonArray(passages.map(::passageJson)),
            "history" to JsonArray(history.map(::entryJson)),
            "target" to str(target),
            "tests" to JsonArray(tests),
        )
    }

    /** Histories drawn by chance, each test with the day it counts for, with the rest each gives and what a session grew it to. */
    fun spacedGapCases(): List<JsonValue> {
        val random = Random(11)
        val start = LocalDate.of(2026, 1, 1).toEpochDay() * DAY_MS
        return (0 until 40).map { case ->
            var at = start + random.nextInt(0, 24) * HOUR_MS
            val outcomes = (0 until case % 15).map {
                at += random.nextInt(1, 24 * 40) * HOUR_MS
                TestOutcome(at, LocalDate.ofEpochDay(at / DAY_MS), random.nextInt(4) == 0)
            }
            val sessionStart = if (outcomes.isEmpty()) at else outcomes[random.nextInt(outcomes.size)].at
            val standing = SpacedGap.of(outcomes)
            obj(
                "outcomes" to JsonArray(outcomes.map { obj("at" to JsonInteger(it.at), "day" to JsonInteger(it.day.toEpochDay()), "slipped" to bool(it.slipped)) }),
                "standing" to (
                    standing?.let {
                        obj(
                            "step" to int(it.step),
                            "restFrom" to JsonInteger(it.restFrom.toEpochDay()),
                            "lastDay" to JsonInteger(it.lastDay.toEpochDay()),
                        )
                    } ?: JsonNull
                    ),
                "sessionStart" to JsonInteger(sessionStart),
                "sessionEnd" to JsonInteger(at),
                "grewTo" to int(SpacedGap.grewTo(outcomes, sessionStart, at)),
            )
        }
    }

    /** Passages with turns drawn by chance, some with none, and the ones a session of a count takes, in order. */
    fun dailyMixCases(): List<JsonValue> {
        val random = Random(5)
        return (0 until 30).map { case ->
            val ids = (0 until case % 16).map { "p$it" }
            val turns = ids.mapNotNull { id ->
                if (random.nextInt(5) == 0) {
                    null
                } else {
                    id to Turn(random.nextBoolean(), random.nextBoolean(), random.nextInt(0, 24) / 8.0, random.nextInt(0, 4))
                }
            }.toMap()
            val count = random.nextInt(0, ids.size + 3)
            val passages = ids.map { GeneratorFixtures.passage(it, Address(42, 3, 16)) }
            obj(
                "ids" to strings(ids),
                "turns" to JsonArray(
                    turns.map { (id, turn) ->
                        obj(
                            "id" to str(id),
                            "due" to bool(turn.due),
                            "trained" to bool(turn.trained),
                            "restPassed" to JsonDecimal(turn.restPassed),
                            "slips" to int(turn.slips),
                        )
                    },
                ),
                "count" to int(count),
                "order" to strings(DailyMix.order(passages, count, turns).map { it.id }),
            )
        }
    }

    private data class Scenario(val passages: List<Passage>, val history: List<HistoryEntry>, val target: String)

    private fun scenarios(): Map<String, Scenario> {
        val long = GeneratorFixtures.LONG_TEXT
        fun passage(id: String, address: Address, translation: String? = ShippedTranslations.KJV, text: String = "Text of $id. It has two sentences.", deleted: Boolean = false) =
            GeneratorFixtures.passage(id, address, translation, text, PassageLevel.ONE, deleted)
        val john = passage("j", Address(42, 3, 16), text = long)
        val psalm = passage("p", Address(18, 23, 1, 23, 6), text = "The Lord is my shepherd; I shall not want. He maketh me to lie down in green pastures.")
        val library = listOf(
            john,
            passage("a", Address(42, 3, 17)),
            passage("b", Address(42, 1, 1)),
            passage("c", Address(44, 8, 28)),
            passage("u", Address(42, 3, 18), ShippedTranslations.TURKONIAK),
            passage("d", Address(42, 3, 19), deleted = true),
            psalm,
        )
        val mistaken = entry("j", 0, TestLevel.L10, 1, listOf(Address(42, 3, 18), Address(42, 3, 20), Address(42, 3, 20)))
        val wrongWords = listOf(WrongWord(15, "whosoevr"), WrongWord(30, "Sonn"), WrongWord(15, "whosoevr"), WrongWord(44, "saved"))
        val slipped = entry("j", 0, TestLevel.L30, 2, wrongWords = wrongWords)
        val psalm78 = passage("l", Address(18, 78, 1, 78, 12), text = (1..12).joinToString(" ") { "Sentence $it begins here, it goes on a little, and it ends now." })
        val ukrainian = listOf(
            passage("t", Address(18, 22, 1, 22, 3), ShippedTranslations.TURKONIAK, "Господь - мій Пастир, тож не матиму нестачі. На зелених пасовиськах Він оселив мене. Мою душу Він навернув."),
            passage("t2", Address(18, 22, 4), ShippedTranslations.TURKONIAK),
            passage("t3", Address(42, 3, 16), ShippedTranslations.TURKONIAK),
            passage("t4", Address(0, 1, 1), ShippedTranslations.TURKONIAK),
        )
        return linkedMapOf(
            "alone" to Scenario(listOf(john), emptyList(), "j"),
            "library" to Scenario(library, listOf(mistaken) + GeneratorFixtures.perfectRun("j", 2), "j"),
            "range" to Scenario(library, GeneratorFixtures.perfectRun("p", 1), "p"),
            "few" to Scenario(library.take(3) + library[4], GeneratorFixtures.perfectRun("j", 1), "j"),
            "ukrainian" to Scenario(ukrainian, GeneratorFixtures.perfectRun("t", 3, TestLevel.L20), "t"),
            "slipped" to Scenario(library, listOf(slipped) + GeneratorFixtures.perfectRun("j", 1), "j"),
            "slipped, last before the next level" to Scenario(library, listOf(slipped) + GeneratorFixtures.perfectRun("j", 3), "j"),
            "long" to Scenario(listOf(psalm78), listOf(entry("l", 0, TestLevel.L30, 1, wrongWords = listOf(WrongWord(97, "x")))), "l"),
        )
    }

    private fun entry(
        passageId: String,
        createdAt: Long,
        level: TestLevel,
        errorCount: Int,
        wrongAddresses: List<Address> = emptyList(),
        wrongWords: List<WrongWord> = emptyList(),
    ) = HistoryEntry(
        id = "h$passageId$createdAt", createdAt = createdAt, sessionId = "s", passageId = passageId, level = level,
        tries = listOf(TestTry(createdAt - 1, createdAt)), question = TestQuestion(), errorCount = errorCount,
        wrongAddresses = wrongAddresses, wrongWords = wrongWords,
    )

    private fun passageJson(passage: Passage) = obj(
        "id" to str(passage.id),
        "translationId" to str(passage.translationId),
        "address" to ints(passage.address.numbers().toList()),
        "text" to str(passage.text),
        "maxLevel" to int(passage.maxLevel.number),
        "deleted" to bool(passage.deleted),
    )

    private fun entryJson(entry: HistoryEntry) = obj(
        "passageId" to str(entry.passageId),
        "createdAt" to JsonInteger(entry.createdAt),
        "level" to int(entry.level.code),
        "errorCount" to int(entry.errorCount),
        "wrongAddresses" to addresses(entry.wrongAddresses),
        "wrongWords" to JsonArray(entry.wrongWords.map { obj("index" to int(it.index), "given" to str(it.given)) }),
    )

    private fun addresses(list: List<Address>) = JsonArray(list.map { ints(it.numbers().toList()) })

    private const val HOUR_MS = 3_600_000L
    private const val DAY_MS = 24 * HOUR_MS
}
