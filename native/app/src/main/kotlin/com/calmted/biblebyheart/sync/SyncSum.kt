package com.calmted.biblebyheart.sync

import java.security.MessageDigest

/** One record of a log as its sum counts it. */
data class SyncSumLine(val part: SyncPart, val id: String, val mark: String)

/**
 * The sum of a log, compared by the phone and the server before either takes the other's
 * changes: the SHA-256, in lowercase hex, of the log's lines sorted in ASCII order and joined by
 * "\n". A line of the records log is "part\tid\tmark"; one of the history is the id alone, as a
 * test is never changed. Ids and marks are plain ASCII, so every platform sorts them alike.
 */
object SyncSum {
    fun of(log: SyncLog, lines: List<SyncSumLine>): String {
        val text = lines.map { line(log, it) }.sorted().joinToString("\n")
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    private fun line(log: SyncLog, line: SyncSumLine): String = when (log) {
        SyncLog.RECORDS -> "${line.part.code}\t${line.id}\t${line.mark}"
        SyncLog.HISTORY -> line.id
    }
}
