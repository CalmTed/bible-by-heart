package com.calmted.biblebyheart.fixtures

import com.calmted.biblebyheart.json.JsonArray
import com.calmted.biblebyheart.json.JsonValue
import com.calmted.biblebyheart.sync.SyncLog
import com.calmted.biblebyheart.sync.SyncPart
import com.calmted.biblebyheart.sync.SyncSum
import com.calmted.biblebyheart.sync.SyncSumLine

/** The sums of logs, as a phone and bbh-api must both make them; bbh-api's tests read them too. */
internal object SyncSumFixtures {
    fun cases(): List<JsonValue> {
        val records = listOf(
            SyncSumLine(SyncPart.TAGS, "5c1e7f0a-0b3c-4d5e-8f90-123456789abc", "m-1"),
            SyncSumLine(SyncPart.PASSAGES, "a", "Z"),
            SyncSumLine(SyncPart.PASSAGES, "B", "z"),
            SyncSumLine(SyncPart.TRAIN_MODES, "built-in", "x.y:z_1"),
            SyncSumLine(SyncPart.SETTINGS, "appLanguage", "0"),
            SyncSumLine(SyncPart.SETTINGS, "app-language", "0"),
        )
        val history = listOf("t-2", "t-10", "T-1", "t_1").map { SyncSumLine(SyncPart.HISTORY, it, "ignored") }
        return listOf(
            case(SyncLog.RECORDS, emptyList()),
            case(SyncLog.HISTORY, emptyList()),
            case(SyncLog.RECORDS, records.take(1)),
            case(SyncLog.RECORDS, records),
            case(SyncLog.RECORDS, records.reversed()),
            case(SyncLog.HISTORY, history),
        ) + listOf(55, 56, 63, 64).map { length ->
            // texts at the edges of SHA-256's 64-byte blocks and its 8-byte length
            case(SyncLog.HISTORY, listOf(SyncSumLine(SyncPart.HISTORY, "x".repeat(length), "")))
        } + case(SyncLog.HISTORY, List(3) { SyncSumLine(SyncPart.HISTORY, "$it".repeat(64), "") })
    }

    private fun case(log: SyncLog, lines: List<SyncSumLine>): JsonValue = obj(
        "log" to str(log.code),
        "lines" to JsonArray(lines.map { strings(listOf(it.part.code, it.id, it.mark)) }),
        "sum" to str(SyncSum.of(log, lines)),
    )
}
