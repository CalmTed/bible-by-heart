package com.calmted.biblebyheart.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.calmted.biblebyheart.sync.SyncForm
import com.calmted.biblebyheart.sync.SyncLog
import com.calmted.biblebyheart.sync.SyncStore
import java.io.File
import java.io.IOException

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

    /** Every touch of the database runs under this lock, so a restore never swaps the file under a work. */
    private val lock = Any()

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
    fun <T> runFor(tag: String, work: (Parts) -> T, onResult: (Result<T>) -> Unit): TaskExecutor.Task {
        var wrote = false
        return executor.run({
            synchronized(lock) {
                val parts = openParts()
                val before = parts.writes.count
                try {
                    work(parts)
                } finally {
                    wrote = parts.writes.count != before
                }
            }
        }) { result ->
            result.exceptionOrNull()?.let { logError(tag, it) }
            onResult(result)
            if (wrote) onLocalWrite()
        }
    }

    /**
     * Called on the main thread after a work of [run] wrote a record that a sync sends (see
     * [LocalWrites]); a sync's own writes, through [runHere], never call it. Set once for the process.
     */
    @Volatile
    var onLocalWrite: () -> Unit = {}

    /**
     * Runs [work] with the stores on this thread, which is a worker already, and returns its result:
     * for work that waits on the network between pieces of disk work, as a sync does, so the lock is
     * never held while it waits.
     */
    fun <T> runHere(work: (Parts) -> T): T = synchronized(lock) { work(openParts()) }

    /**
     * Replaces the whole state with the database file [source], which may be an older version of
     * this schema. The file is copied, checked and migrated first, so the state is replaced only
     * when that copy opens, passes sqlite's quick check and migrates. The state as it was is kept
     * beside the database first. On a failure the state stays as it was, and the failure reaches
     * [onResult].
     */
    fun restore(source: File, onResult: (Result<Unit>) -> Unit): TaskExecutor.Task =
        restoreState(BACKUP_TAG, { staging -> copyBackup(source, staging) }, onResult)

    /**
     * As [replaceState], for a restored backup: it never brings a sign-in, what was synced, nor a yes
     * to anonymous statistics. The phone keeps its own, and its sync starts over from the backup,
     * which wins.
     */
    fun restoreState(tag: String, fill: (staging: File) -> Unit, onResult: (Result<Unit>) -> Unit): TaskExecutor.Task =
        replaceState(tag, { staging ->
            fill(staging)
            val own = runCatching { openParts() }.getOrNull()
            val session = own?.device?.accountSession()
            val syncChoice = own?.device?.syncChoice()
            val syncedAt = own?.device?.syncedAt()
            val statisticsFrom = own?.device?.statisticsFrom()
            val accounts = own?.sync?.accounts().orEmpty()
            Database.open(staging, AppSchema.schema).use { db ->
                val restored = Parts(db, clock)
                restored.inTransaction {
                    restored.device.setAccountSession(session)
                    restored.device.forgetSync()
                    syncChoice?.let(restored.device::setSyncChoice)
                    syncedAt?.let(restored.device::setSyncedAt)
                    restored.device.setStatisticsFrom(statisticsFrom)
                    restored.sync.restoredOver(accounts)
                }
            }
        }, onResult)

    /**
     * Replaces the whole state with the one [fill] writes: [fill] gets a staging file path and
     * leaves a finished database there (a copy of a backup, or a new one written with the current
     * schema). The state is replaced only when [fill] returns; a failure leaves the state as it was, and reaches [onResult]. A failure is kept
     * in the device log under [tag]. [after] runs on the worker once the state is replaced.
     */
    fun replaceState(
        tag: String, fill: (staging: File) -> Unit, onResult: (Result<Unit>) -> Unit, after: () -> Unit = {},
    ): TaskExecutor.Task =
        executor.run({
            synchronized(lock) {
                replaceWith(fill)
                after()
            }
        }) { result ->
            result.exceptionOrNull()?.let { logError(tag, it) }
            onResult(result)
        }

    /**
     * Replaces the whole state with an empty one, as a new install has; see [replaceState]. It
     * keeps only when the old app's data was moved, so that data is never moved in again. A
     * failure is kept in the device log under [tag].
     */
    fun wipe(tag: String, onResult: (Result<Unit>) -> Unit): TaskExecutor.Task =
        replaceState(tag, { staging ->
            val oldAppMovedAt = runCatching { openParts().device.oldAppMovedAt() }.getOrNull()
            Database.open(staging, AppSchema.schema).use { db ->
                oldAppMovedAt?.let { Parts(db, clock).device.setOldAppMovedAt(it) }
            }
        }, onResult, after = { otherAccountFile(file).delete() })

    /**
     * Removes every test from the history, with all that is counted from it, and keeps everything
     * else: the state is replaced by a copy without them; see [replaceState]. What was synced of it is
     * forgotten, so a phone that syncs again gets the account's history back.
     */
    fun removeHistory(onResult: (Result<Unit>) -> Unit): TaskExecutor.Task =
        replaceState(HISTORY_TAG, { staging ->
            openParts().copyTo(staging)
            Database.open(staging, AppSchema.schema).use { db ->
                AppSchema.dropHistory(db)
                val parts = Parts(db, clock)
                parts.sync.forget(SyncLog.HISTORY)
                parts.device.forgetSyncedAt()
            }
        }, onResult)

    /**
     * Takes another account's records off this phone (see [AppSchema.dropRecords]): the state as it
     * was is kept first, in a silent copy beside the database that the next such removal replaces;
     * see [replaceState].
     */
    fun removeOtherAccount(onResult: (Result<Unit>) -> Unit): TaskExecutor.Task =
        replaceState(SYNC_TAG, { staging ->
            val parts = openParts()
            parts.keepCopyTo(otherAccountFile(file))
            parts.copyTo(staging)
            Database.open(staging, AppSchema.schema).use { db ->
                AppSchema.dropRecords(db, SyncForm.PHONE_SETTINGS.map { it.code })
                // As on a new phone that signs in: «Selected» is made again at the next start.
                Parts(db, clock).device.forgetSelectedTag()
            }
        }, onResult)

    /** Deletes every passage as a person deletes one: their history stays and still counts. */
    fun removePassages(onResult: (Result<Unit>) -> Unit): TaskExecutor.Task =
        runFor(PASSAGES_TAG, { parts ->
            parts.inTransaction { parts.passages.all().forEach { parts.passages.delete(it.id) } }
        }, onResult)

    /** Runs on the worker thread under [lock]; see [replaceState]. */
    private fun replaceWith(fill: (File) -> Unit) {
        val staging = File(file.parentFile, file.name + RESTORE_SUFFIX)
        SQLiteDatabase.deleteDatabase(staging)
        SQLiteDatabase.deleteDatabase(Database.snapshotFile(staging))
        try {
            fill(staging)
            // A live database that cannot be opened has no state to keep; the replacement takes its place.
            runCatching { openParts() }.getOrNull()?.keepCopyTo(beforeRestoreFile(file))
            parts?.close()
            parts = null
            Database.deleteSidecars(file)
            if (!staging.renameTo(file)) throw IOException("the restored database could not be put in place")
        } finally {
            SQLiteDatabase.deleteDatabase(staging)
            SQLiteDatabase.deleteDatabase(Database.snapshotFile(staging))
        }
    }

    /** Copies the backup [source] to [staging], and checks it is a whole database; see [restore]. */
    private fun copyBackup(source: File, staging: File) {
        source.copyTo(staging, overwrite = true)
        checkHeader(staging)
        Database.open(staging, AppSchema.schema).use(::checkIntact)
    }

    /**
     * Refuses a file that does not start with sqlite's header. Sqlite itself would take an empty or
     * foreign file for a new database and empty the state, so the header is checked first.
     */
    private fun checkHeader(source: File) {
        val head = ByteArray(SQLITE_HEADER.size)
        source.inputStream().use { input -> input.read(head) }
        if (!head.contentEquals(SQLITE_HEADER)) throw IOException("the backup file is not a database")
    }

    private fun checkIntact(db: SQLiteDatabase) {
        val verdict = db.rawQuery("PRAGMA quick_check", null).use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
        if (verdict != "ok") throw IOException("the backup file is damaged")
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

    /** Opens the database on first use. Called only under [lock]. */
    private fun openParts(): Parts =
        parts ?: Parts(Database.open(file, AppSchema.schema), clock).also { parts = it }

    private fun keep(kind: LogKind, tag: String, message: String) {
        val entry = LogEntry(
            id = RecordId.random(),
            createdAt = clock(),
            kind = kind,
            tag = tag,
            message = message,
        )
        executor.run({ synchronized(lock) { openParts().log.append(entry) } }) {}
    }

    /**
     * The stores of every part. sqlite serializes writes from the worker threads; a write that
     * spans parts runs in [inTransaction] so it is stored whole or not at all.
     */
    class Parts internal constructor(private val db: SQLiteDatabase, clock: () -> Long) {
        /** The records written here that a sync sends; see [Storage.onLocalWrite]. */
        val writes = LocalWrites()
        val settings = SettingsStore(db, clock, writes)
        val passages = PartStore(db, clock, "passages", PartRowShapes.passages, writes)
        val tags = PartStore(db, clock, "tags", PartRowShapes.tags, writes)
        val trainModes = PartStore(db, clock, "train_modes", PartRowShapes.trainModes, writes)
        val device = DeviceStore(db)
        val history = HistoryStore(db, device)
        val passageTexts = PassageTextStore(db, clock)
        val reports = ReportStore(db)
        val log = LogStore(db)
        val sync = SyncStore(db)

        /**
         * Runs [work] in one transaction: if it throws, none of its writes are kept. Each store
         * call is a transaction inside it, so a store call that fails undoes the whole of [work]
         * at its end, even when [work] catches the failure and goes on.
         */
        fun <T> inTransaction(work: () -> T): T = db.inTransaction(work)

        /** Writes a copy of the whole database to [target], a new file. */
        internal fun copyTo(target: File) = Database.writeCopy(db, target)

        /** Keeps a copy of the whole database at [target], replacing the one there. */
        internal fun keepCopyTo(target: File) = Database.keepCopy(db, target)

        /** Closes the database; the next work opens it again. */
        internal fun close() = db.close()
    }

    companion object {
        /** The name of the app's database file. */
        const val FILE_NAME = "bible-by-heart.db"

        /** The first bytes of every sqlite database file. */
        private val SQLITE_HEADER = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)

        /** Added to the database's name for the copy of a restore's file while it is checked. */
        private const val RESTORE_SUFFIX = ".restore"

        /** Added to the database's name for the copy of the state kept before a restore. */
        private const val BEFORE_RESTORE_SUFFIX = ".before-restore"

        /** The copy of the state kept beside [file] before a restore replaces it. */
        internal fun beforeRestoreFile(file: File): File = File(file.parentFile, file.name + BEFORE_RESTORE_SUFFIX)

        /** The silent copy of the state kept beside [file] before another account's records leave it. */
        internal fun otherAccountFile(file: File): File = File(file.parentFile, file.name + ".other-account")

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

        /** The log tag of sync with the account: each run's end. */
        const val SYNC_TAG = "sync"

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
