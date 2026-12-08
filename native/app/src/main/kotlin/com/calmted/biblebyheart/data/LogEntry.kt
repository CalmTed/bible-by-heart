package com.calmted.biblebyheart.data

/** One line of the device's log: an event the app went through, or an error it met. Never synced. */
data class LogEntry(
    val id: String,
    val createdAt: Long,
    val kind: LogKind,
    val tag: String,
    val message: String,
)

enum class LogKind { EVENT, ERROR }
