package com.calmted.biblebyheart.sync

/**
 * The two numbered logs the server keeps for an account, and the parts each holds. Mirrors the
 * bbh-shared contract package.
 */
enum class SyncLog(val code: String, val parts: List<SyncPart>) {
    RECORDS("records", listOf(SyncPart.TAGS, SyncPart.PASSAGES, SyncPart.TRAIN_MODES, SyncPart.SETTINGS)),
    HISTORY("history", listOf(SyncPart.HISTORY)),
}

enum class SyncPart(val code: String) {
    TAGS("tags"),
    PASSAGES("passages"),
    TRAIN_MODES("trainModes"),
    SETTINGS("settings"),
    HISTORY("history"),
}
