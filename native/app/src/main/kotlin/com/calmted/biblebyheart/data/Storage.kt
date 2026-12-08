package com.calmted.biblebyheart.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.io.File

/**
 * The app's stored state, one store per part. The stores are reached only inside [run], which
 * does the work on the [TaskExecutor] and hands the result back on the main thread, so no disk
 * work ever runs on the main thread.
 *
 * The database is opened, and migrated, by the first work that needs it, on a worker thread.
 * A failure to open reaches that work's result, and the next work tries again.
 */
class Storage(
    private val file: File,
    private val executor: TaskExecutor,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private var parts: Parts? = null

    /**
     * Runs [work] with the stores on a worker thread; its result arrives on the main thread. A
     * failed work also leaves an error in the device log.
     */
    fun <T> run(work: (Parts) -> T, onResult: (Result<T>) -> Unit): TaskExecutor.Task =
        runFor(STORAGE_TAG, work, onResult)

    /**
     * As [run], for the work of a feature: a failed work is kept in the device log under [tag],
     * the feature's tag, instead of the storage's.
     */
    fun <T> runFor(tag: String, work: (Parts) -> T, onResult: (Result<T>) -> Unit): TaskExecutor.Task =
        executor.run({ work(openParts()) }) { result ->
            result.exceptionOrNull()?.let { logError(tag, it) }
            onResult(result)
        }

    /**
     * Keeps an event of a feature in the device log. [message] is a short fixed phrase, never
     * passage text or a token: the log is stored unchecked.
     */
    fun logEvent(tag: String, message: String) {
        keep(LogKind.EVENT, tag, message)
    }

    /**
     * Keeps [error] in the device log by its class alone: a message can hold passage text, and
     * the log is stored unchecked. A failure to keep it is dropped, since nothing is left to
     * report it to.
     */
    fun logError(tag: String, error: Throwable) {
        keep(LogKind.ERROR, tag, error::class.java.simpleName)
    }

    private fun openParts(): Parts = synchronized(this) {
        parts ?: Parts(Database.open(file, AppSchema.schema), clock).also { parts = it }
    }

    private fun keep(kind: LogKind, tag: String, message: String) {
        val entry = LogEntry(
            id = RecordId.random(),
            createdAt = clock(),
            kind = kind,
            tag = tag,
            message = message,
        )
        executor.run({ openParts().log.append(entry) }) {}
    }

    /**
     * The stores of every part. sqlite serializes writes from the worker threads; a write that
     * spans parts runs in [inTransaction] so it is stored whole or not at all.
     */
    class Parts internal constructor(private val db: SQLiteDatabase, clock: () -> Long) {
        val settings = SettingsStore(db, clock)
        val passages = PartStore(db, clock, "passages", PartRowShapes.passages)
        val tags = PartStore(db, clock, "tags", PartRowShapes.tags)
        val trainModes = PartStore(db, clock, "train_modes", PartRowShapes.trainModes)
        val namedTranslations = PartStore(db, clock, "named_translations", PartRowShapes.namedTranslations)
        val history = HistoryStore(db)
        val device = DeviceStore(db)
        val passageTexts = PassageTextStore(db, clock)
        val reports = ReportStore(db)
        val log = LogStore(db)

        /**
         * Runs [work] in one transaction: if it throws, none of its writes are kept. Each store
         * call is a transaction inside it, so a store call that fails undoes the whole of [work]
         * at its end, even when [work] catches the failure and goes on.
         */
        fun <T> inTransaction(work: () -> T): T = db.inTransaction(work)

        /** Writes a copy of the whole database to [target], a new file. */
        internal fun copyTo(target: File) = Database.writeCopy(db, target)
    }

    companion object {
        /** The name of the app's database file. */
        const val FILE_NAME = "bible-by-heart.db"

        private val appExecutor: TaskExecutor by lazy { TaskExecutor.forApp() }
        private var appStorage: Storage? = null

        /** The one store of this process, shared by the activity and by the reminder receiver. */
        fun forApp(context: Context): Storage = synchronized(this) {
            appStorage ?: Storage(context.getDatabasePath(FILE_NAME), appExecutor).also { appStorage = it }
        }

        /** The log tag of the errors [run] keeps. */
        private const val STORAGE_TAG = "storage"

        /** The log tag of the settings feature, for [runFor] and [logEvent]. */
        const val SETTINGS_TAG = "settings"

        /** The log tag of the passages feature, for [runFor] and [logEvent]. */
        const val PASSAGES_TAG = "passages"

        /** The log tag of the training history: each test and step back kept in it. */
        const val HISTORY_TAG = "history"

        /** The log tag of training sessions: their ends, levels taken and the summaries read. */
        const val TRAINING_TAG = "training"

        /** The log tag of fetched passage texts. */
        const val TRANSLATIONS_TAG = "translations"

        /** The log tag of the move of the old app's data. */
        const val OLD_APP_TAG = "oldapp"

        /** The log tag of the backup file made for the share sheet. */
        const val BACKUP_TAG = "backup"
    }
}
