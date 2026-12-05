package com.calmted.biblebyheart.data

import com.calmted.biblebyheart.address.Address
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class HistoryJsonTest {
    private val john316 = Address(42, 3, 16)
    private val psalm23 = Address(18, 23, 1, 23, 6)

    @Test
    fun aFullQuestionReadsBackAsWritten() {
        val question = TestQuestion(
            addressOptions = listOf(john316, psalm23),
            passageOptionIds = listOf("p1", "p2"),
            missingWords = listOf(0, 4, 7),
            showsAddress = false,
            sentences = 1..2,
        )
        assertEquals(question, HistoryJson.question(HistoryJson.question(question)))
    }

    @Test
    fun anEmptyQuestionIsStoredAsAnEmptyObject() {
        assertEquals("{}", HistoryJson.question(TestQuestion()))
        assertEquals(TestQuestion(), HistoryJson.question("{}"))
    }

    @Test
    fun theStoredShapeStaysAsWritten() {
        assertEquals(
            """[{"startedAt":1,"finishedAt":2}]""",
            HistoryJson.tries(listOf(TestTry(1, 2))),
        )
        assertEquals(
            """[{"book":18,"startChapter":23,"startVerse":1,"endChapter":23,"endVerse":6},""" +
                """{"book":42,"startChapter":3,"startVerse":16}]""",
            HistoryJson.addresses(listOf(psalm23, john316)),
        )
        assertEquals("""["wrong-word","level-down"]""", HistoryJson.errorKinds(listOf(TestErrorKind.WRONG_WORD, TestErrorKind.LEVEL_DOWN)))
        assertEquals("""[{"index":3,"given":"\"світ\""}]""", HistoryJson.wrongWords(listOf(WrongWord(3, "\"світ\""))))
        assertEquals("""{"sentences":[0,0]}""", HistoryJson.question(TestQuestion(sentences = 0..0)))
    }

    @Test
    fun everyListReadsBackAsWritten() {
        val tries = listOf(TestTry(1_700_000_000_000, 1_700_000_004_321), TestTry(5, 6))
        assertEquals(tries, HistoryJson.tries(HistoryJson.tries(tries)))
        val kinds = TestErrorKind.entries
        assertEquals(kinds, HistoryJson.errorKinds(HistoryJson.errorKinds(kinds)))
        val addresses = listOf(john316, psalm23)
        assertEquals(addresses, HistoryJson.addresses(HistoryJson.addresses(addresses)))
        val ids = listOf("a", "b,c")
        assertEquals(ids, HistoryJson.ids(HistoryJson.ids(ids)))
        val words = listOf(WrongWord(0, "Бо"), WrongWord(12, ""))
        assertEquals(words, HistoryJson.wrongWords(HistoryJson.wrongWords(words)))
    }

    @Test
    fun unreadableTextIsReportedNotGuessed() {
        assertThrows(StoredDataException::class.java) { HistoryJson.tries("[{") }
        assertThrows(StoredDataException::class.java) { HistoryJson.tries("""[{"startedAt":1}]""") }
        assertThrows(StoredDataException::class.java) { HistoryJson.errorKinds("""["typo"]""") }
        assertThrows(StoredDataException::class.java) { HistoryJson.addresses("""[{"book":66,"startChapter":1,"startVerse":1}]""") }
        assertThrows(StoredDataException::class.java) { HistoryJson.question("""{"sentences":[1]}""") }
        assertThrows(StoredDataException::class.java) { HistoryJson.ids("""[1]""") }
        assertThrows(StoredDataException::class.java) { HistoryJson.wrongWords("""{}""") }
    }
}
