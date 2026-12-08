package com.calmted.biblebyheart.settings

import com.calmted.biblebyheart.data.LogEntry
import com.calmted.biblebyheart.data.LogKind
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class LogTextTest {
    private val utc = ZoneId.of("UTC")
    private val morning = Instant.parse("2026-12-08T06:48:12Z").toEpochMilli()

    private fun entry(kind: LogKind, message: String) = LogEntry(
        id = "id-$message",
        createdAt = morning,
        kind = kind,
        tag = "training",
        message = message,
    )

    @Test
    fun aLineHasItsTimeInTheZoneItIsWrittenIn() {
        assertEquals(
            "2026-12-08 06:48:12 EVENT training: session ended",
            LogText.line(entry(LogKind.EVENT, "session ended"), utc),
        )
        assertEquals(
            "2026-12-08 08:48:12 EVENT training: session ended",
            LogText.line(entry(LogKind.EVENT, "session ended"), ZoneOffset.ofHours(2)),
        )
    }

    @Test
    fun anErrorLineSaysErrorAndAnEventLineSaysEvent() {
        assertEquals(
            "2026-12-08 06:48:12 ERROR training: SQLiteException",
            LogText.line(entry(LogKind.ERROR, "SQLiteException"), utc),
        )
    }

    @Test
    fun theExportStartsWithTheVersionAndKeepsTheOrderGiven() {
        val newer = entry(LogKind.ERROR, "IOException")
        val older = entry(LogKind.EVENT, "test kept")
        assertEquals(
            listOf(
                "Bible by Heart 0.3.30",
                "2026-12-08 06:48:12 ERROR training: IOException",
                "2026-12-08 06:48:12 EVENT training: test kept",
            ).joinToString("\n"),
            LogText.export("0.3.30", listOf(newer, older), utc),
        )
    }

    @Test
    fun anEmptyLogExportsOnlyTheVersionLine() {
        assertEquals("Bible by Heart 0.3.30", LogText.export("0.3.30", emptyList(), utc))
    }
}
