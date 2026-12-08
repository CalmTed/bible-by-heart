package com.calmted.biblebyheart.settings

import com.calmted.biblebyheart.data.LogEntry
import com.calmted.biblebyheart.data.LogKind
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * The device log as text: one line per entry, in the order given (newest first from the store), for
 * the log page and for the share sheet.
 */
object LogText {
    private val stamp = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

    /** One entry: its time in [zone], its kind, its tag and its message. */
    fun line(entry: LogEntry, zone: ZoneId): String {
        val time = Instant.ofEpochMilli(entry.createdAt).atZone(zone).format(stamp)
        val kind = if (entry.kind == LogKind.ERROR) "ERROR" else "EVENT"
        return "$time $kind ${entry.tag}: ${entry.message}"
    }

    /** The whole log under a first line naming the app's [version]. */
    fun export(version: String, entries: List<LogEntry>, zone: ZoneId): String =
        (listOf("Bible by Heart $version") + entries.map { line(it, zone) }).joinToString("\n")
}
