package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.data.HistoryJson
import com.calmted.biblebyheart.data.StoredDataException
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestTry
import com.calmted.biblebyheart.data.asArray
import com.calmted.biblebyheart.data.asBoolean
import com.calmted.biblebyheart.data.asInt
import com.calmted.biblebyheart.data.asLong
import com.calmted.biblebyheart.data.asObject
import com.calmted.biblebyheart.data.asString
import com.calmted.biblebyheart.data.asStringOrNull
import com.calmted.biblebyheart.data.required
import com.calmted.biblebyheart.data.stored
import com.calmted.biblebyheart.data.toJson
import com.calmted.biblebyheart.json.Json
import com.calmted.biblebyheart.json.JsonArray
import com.calmted.biblebyheart.json.JsonBoolean
import com.calmted.biblebyheart.json.JsonException
import com.calmted.biblebyheart.json.JsonInteger
import com.calmted.biblebyheart.json.JsonNull
import com.calmted.biblebyheart.json.JsonObject
import com.calmted.biblebyheart.json.JsonString
import com.calmted.biblebyheart.json.JsonValue

/**
 * A training session as its screen saves it, so a rotation or the process being stopped builds
 * the same session again instead of planning a new one: the session's [sessionId], its [tests] as
 * planned, in the order they are asked, and where it stands. [run] is where the session stands
 * with its tests left out, the missed tests waiting later in it included; the test being asked
 * has had the [tries] so far, the one under way began at [tryStartedAt] on the wall clock, it has
 * been asked for [spent] milliseconds, and [firstWords] are typed in its field.
 *
 * The text lives only in the saved screen state, never on disk, so its member names may change
 * with the app.
 */
data class SavedTraining(
    val sessionId: String,
    val tests: List<Test>,
    val run: TrainingRun,
    val tries: List<TestTry>,
    val tryStartedAt: Long,
    val spent: Long,
    val firstWords: String,
) {
    /** A test as it was planned, with the passage's [perfectRun] as the session found it. */
    data class Test(val planned: PlannedTest, val perfectRun: Int)

    fun encode(): String = Json.encode(
        JsonObject(
            mapOf(
                "sessionId" to JsonString(sessionId),
                "tests" to JsonArray(tests.map(::test)),
                "current" to number(run.current),
                "picked" to (run.picked?.let(::answer) ?: JsonNull),
                "wrongs" to JsonArray(run.wrongs.map(::answer)),
                "looking" to (run.looking?.let(::number) ?: JsonNull),
                "putBack" to JsonArray(run.putBack.map(::number)),
                "typed" to run.typed.toJson(),
                "cuts" to number(run.cuts),
                "hint" to (run.hint?.let(::number) ?: JsonNull),
                "textChecked" to JsonBoolean(run.textChecked),
                "warned" to JsonBoolean(run.warned),
                "waiting" to JsonArray(run.waiting.map { (at, waiting) -> waiting(at, waiting) }),
                "tries" to tries(tries),
                "tryStartedAt" to JsonInteger(tryStartedAt),
                "spent" to JsonInteger(spent),
                "firstWords" to JsonString(firstWords),
            ),
        ),
    )

    companion object {
        /** The session [sessionId] standing where [run] does, with the test being asked as the rest says. */
        fun of(sessionId: String, run: TrainingRun, tries: List<TestTry>, tryStartedAt: Long, spent: Long, firstWords: String) = SavedTraining(
            sessionId,
            run.tests.map { Test(it.planned, it.standing.perfectRun) },
            run.copy(tests = emptyList()),
            tries,
            tryStartedAt,
            spent,
            firstWords,
        )

        /** The session [encode] wrote as [text]; a [StoredDataException] when it is not one. */
        fun decode(text: String): SavedTraining {
            val members = try {
                Json.decode(text)
            } catch (e: JsonException) {
                throw StoredDataException("not JSON: ${e.message}")
            }.asObject()
            val tests = members.required("tests").asArray().map(::test)
            val run = TrainingRun(
                tests = emptyList(),
                current = members.required("current").asInt(),
                picked = members.required("picked").let { if (it == JsonNull) null else answer(it) },
                wrongs = members.required("wrongs").asArray().map(::answer),
                looking = members.required("looking").let { if (it == JsonNull) null else it.asInt() },
                putBack = members.required("putBack").asArray().map { it.asInt() },
                typed = members.required("typed").asStringOrNull(),
                cuts = members.required("cuts").asInt(),
                hint = members.required("hint").let { if (it == JsonNull) null else it.asInt() },
                textChecked = members.required("textChecked").asBoolean(),
                warned = members.required("warned").asBoolean(),
                waiting = members.required("waiting").asArray().associate(::waiting),
            )
            if (run.current !in 0..tests.size) throw StoredDataException("the test asked is not in the session: ${run.current}")
            run.waiting.keys.firstOrNull { it !in run.current until tests.size }?.let { throw StoredDataException("a waiting test is not ahead in the session: $it") }
            return SavedTraining(
                sessionId = members.required("sessionId").asString(),
                tests = tests,
                run = run,
                tries = tries(members.required("tries")),
                tryStartedAt = members.required("tryStartedAt").asLong(),
                spent = members.required("spent").asLong(),
                firstWords = members.required("firstWords").asString(),
            )
        }

        private fun number(value: Int): JsonValue = JsonInteger(value.toLong())

        private fun tries(tries: List<TestTry>): JsonValue =
            JsonArray(tries.map { JsonArray(listOf(JsonInteger(it.startedAt), JsonInteger(it.finishedAt))) })

        private fun tries(value: JsonValue): List<TestTry> = value.asArray().map { pair ->
            val times = pair.asArray()
            if (times.size != 2) throw StoredDataException("a try is a start and a finish: $pair")
            TestTry(times[0].asLong(), times[1].asLong())
        }

        private fun waiting(at: Int, waiting: TrainingRun.Waiting): JsonValue = JsonObject(
            mapOf(
                "at" to number(at),
                "wrongs" to JsonArray(waiting.wrongs.map(::answer)),
                "putBack" to JsonArray(waiting.putBack.map(::number)),
                "typed" to waiting.typed.toJson(),
                "cuts" to number(waiting.cuts),
                "textChecked" to JsonBoolean(waiting.textChecked),
                "warned" to JsonBoolean(waiting.warned),
                "tries" to tries(waiting.tries),
                "spent" to JsonInteger(waiting.spent),
            ),
        )

        private fun waiting(value: JsonValue): Pair<Int, TrainingRun.Waiting> {
            val members = value.asObject()
            return members.required("at").asInt() to TrainingRun.Waiting(
                wrongs = members.required("wrongs").asArray().map(::answer),
                putBack = members.required("putBack").asArray().map { it.asInt() },
                typed = members.required("typed").asStringOrNull(),
                cuts = members.required("cuts").asInt(),
                textChecked = members.required("textChecked").asBoolean(),
                warned = members.required("warned").asBoolean(),
                tries = tries(members.required("tries")),
                spent = members.required("spent").asLong(),
            )
        }

        private fun test(test: Test): JsonValue = JsonObject(
            mapOf(
                "passageId" to JsonString(test.planned.passageId),
                "level" to number(test.planned.level.code),
                "question" to JsonString(HistoryJson.question(test.planned.question)),
                "perfectRun" to number(test.perfectRun),
            ),
        )

        private fun test(value: JsonValue): Test {
            val members = value.asObject()
            val level = members.required("level").asInt()
            return Test(
                PlannedTest(
                    members.required("passageId").asString(),
                    stored(TestLevel.of(level), "test level $level"),
                    HistoryJson.question(members.required("question").asString()),
                ),
                members.required("perfectRun").asInt(),
            )
        }

        private fun answer(answer: Answer): JsonValue {
            val members: Map<String, JsonValue> = when (answer) {
                is Answer.Option -> mapOf("option" to number(answer.index))
                is Answer.At -> mapOf("at" to HistoryJson.address(answer.address))
                is Answer.Found -> mapOf("found" to JsonString(answer.passageId))
                is Answer.Word -> mapOf("gap" to number(answer.gap), "word" to number(answer.word))
                is Answer.Taken -> mapOf("taken" to JsonString(answer.word), "typed" to JsonString(answer.typed))
                is Answer.Typed -> mapOf("text" to JsonString(answer.text))
                is Answer.Pasted -> mapOf("pasted" to JsonString(answer.typed))
            }
            return JsonObject(members)
        }

        private fun answer(value: JsonValue): Answer {
            val members = value.asObject()
            members["option"]?.let { return Answer.Option(it.asInt()) }
            members["at"]?.let { return Answer.At(HistoryJson.address(it)) }
            members["found"]?.let { return Answer.Found(it.asString()) }
            members["gap"]?.let { return Answer.Word(it.asInt(), members.required("word").asInt()) }
            members["taken"]?.let { return Answer.Taken(members.required("typed").asString(), it.asString()) }
            members["text"]?.let { return Answer.Typed(it.asString()) }
            members["pasted"]?.let { return Answer.Pasted(it.asString()) }
            throw StoredDataException("not an answer: $value")
        }
    }
}
