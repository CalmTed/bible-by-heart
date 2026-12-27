package com.calmted.biblebyheart.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.StartRoute
import com.calmted.biblebyheart.account.AccountFlows
import com.calmted.biblebyheart.account.AccountNews
import com.calmted.biblebyheart.account.AccountResult
import com.calmted.biblebyheart.account.AccountSummary
import com.calmted.biblebyheart.account.SessionStore
import com.calmted.biblebyheart.api.ApiClient
import com.calmted.biblebyheart.api.ApiHost
import com.calmted.biblebyheart.backup.BackupExport
import com.calmted.biblebyheart.backup.BackupRestore
import com.calmted.biblebyheart.feedback.AppVersion
import com.calmted.biblebyheart.feedback.Report
import com.calmted.biblebyheart.feedback.ReportQueue
import com.calmted.biblebyheart.feedback.ReportSender
import com.calmted.biblebyheart.home.HomeMessages
import com.calmted.biblebyheart.home.HomeSummary
import com.calmted.biblebyheart.home.KeptMessages
import com.calmted.biblebyheart.oldapp.OldAppStorage
import com.calmted.biblebyheart.onboarding.AddedPassage
import com.calmted.biblebyheart.onboarding.ChosenPassage
import com.calmted.biblebyheart.onboarding.OnboardingStart
import com.calmted.biblebyheart.passages.PassageAbout
import com.calmted.biblebyheart.passages.PassageChange
import com.calmted.biblebyheart.passages.PassageJoin
import com.calmted.biblebyheart.passages.PassageList
import com.calmted.biblebyheart.passages.SavedPassageEdit
import com.calmted.biblebyheart.passages.SavedPassages
import com.calmted.biblebyheart.passages.TagChoice
import com.calmted.biblebyheart.reminders.ReminderNotice
import com.calmted.biblebyheart.reminders.Reminders
import com.calmted.biblebyheart.settings.PhoneReset
import com.calmted.biblebyheart.settings.SelectedTag
import com.calmted.biblebyheart.settings.SettingsPage
import com.calmted.biblebyheart.settings.SwipeTagAdd
import com.calmted.biblebyheart.settings.TagDetail
import com.calmted.biblebyheart.settings.TagsPage
import com.calmted.biblebyheart.settings.TrainModeEdit
import com.calmted.biblebyheart.settings.TrainModesPage
import com.calmted.biblebyheart.stats.AnonymousStatistics
import com.calmted.biblebyheart.stats.CalendarDays
import com.calmted.biblebyheart.stats.DaySummary
import com.calmted.biblebyheart.stats.StatsSummary
import com.calmted.biblebyheart.suggestions.SuggestionKey
import com.calmted.biblebyheart.suggestions.SuggestionText
import com.calmted.biblebyheart.suggestions.SuggestionTexts
import com.calmted.biblebyheart.suggestions.SuggestionList
import com.calmted.biblebyheart.suggestions.Suggestions
import com.calmted.biblebyheart.sync.OtherRecords
import com.calmted.biblebyheart.sync.SyncChoice
import com.calmted.biblebyheart.sync.SyncDriver
import com.calmted.biblebyheart.sync.SyncOwner
import com.calmted.biblebyheart.sync.SyncQuestion
import com.calmted.biblebyheart.training.FinishSummary
import com.calmted.biblebyheart.training.LevelRise
import com.calmted.biblebyheart.training.SavedTraining
import com.calmted.biblebyheart.training.TrainingPlan
import com.calmted.biblebyheart.training.TrainingResults
import com.calmted.biblebyheart.translations.Fetched
import com.calmted.biblebyheart.translations.PassageTextCache
import com.calmted.biblebyheart.translations.Requests
import com.calmted.biblebyheart.translations.TextRequests
import com.calmted.biblebyheart.translations.TranslationText
import com.calmted.biblebyheart.ui.AppLanguage
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Every disk and network call a screen asks for: each runs on a worker and calls back on the
 * main thread. Built per activity from its [context], whose resources give the interface
 * language and the built-in tag's name; the workers, the open database, the API client and the
 * read suggestions are one per process and never hold an activity.
 */
class AppData(context: Context) {
    private val appContext: Context = context.applicationContext

    /** The language the interface is in, which lists and names follow. */
    val interfaceLanguage: BookNameLanguage =
        BookNameLanguage.of(context.resources.configuration.locales[0].language) ?: BookNameLanguage.ENGLISH

    /** The built-in tag's name in the interface's language, as [TagNames] shows it. */
    private val selectedTagName: String = context.getString(R.string.tag_selected_name)

    private val storage: Storage = Storage.forApp(appContext)

    private val accounts = AccountFlows(api, executor, storage, sharedNews)

    /** Tells the screens that show the account each time it changes. */
    val accountNews: AccountNews get() = sharedNews

    /** Reads the stored settings, then calls [onRead] on the main thread. */
    fun readSettings(onRead: (Result<Settings>) -> Unit): TaskExecutor.Task =
        storage.runFor(Storage.SETTINGS_TAG, { it.settings.read() }, onRead)

    /**
     * Finds where a fresh start opens (see [StartRoute]), moving the old app's data, and reads the
     * settings after it, since the move can bring the old app's; calls [onFound] on the main thread.
     */
    fun findStart(onFound: (Result<Pair<StartRoute.Route, Settings>>) -> Unit): TaskExecutor.Task {
        val oldFile = appContext.getDatabasePath(OldAppStorage.FILE_NAME)
        val now = System.currentTimeMillis()
        return storage.run({ startRoute(it, oldFile, now) to it.settings.read() }, onFound)
    }

    /** Moves the old app data, then hands [onFound] what it found, on the main thread. */
    fun findRoute(onFound: (Result<StartRoute.Route>) -> Unit): TaskExecutor.Task {
        val oldFile = appContext.getDatabasePath(OldAppStorage.FILE_NAME)
        val now = System.currentTimeMillis()
        return storage.run({ startRoute(it, oldFile, now) }, onFound)
    }

    /** Where the app opens, on a worker: the old app's data is moved, and «Selected» is made on the first start. */
    private fun startRoute(parts: Storage.Parts, oldFile: File, now: Long): StartRoute.Route {
        val route = StartRoute.find(parts, oldFile, now)
        SelectedTag.ensure(parts, selectedTagName, now)
        return route
    }

    /**
     * Remembers that the person went on from the note about the old app's daily copy, so a later
     * start does not show it again. A failed write only means the note comes back once more.
     */
    fun copyNoteSeen() {
        val now = System.currentTimeMillis()
        storage.run({ it.device.setCopyNoteSeenAt(now) }) {}
    }

    /**
     * Stores [change] to the settings (see [SettingsPage.change]) and sets the reminder again, as
     * a reminder setting may have moved it; then calls [onStored] on the main thread.
     */
    fun changeSettings(change: (Settings) -> Settings, onStored: (Result<Settings>) -> Unit) {
        storage.runFor(Storage.SETTINGS_TAG, { SettingsPage.change(it, change) }) { stored ->
            stored.onSuccess {
                storage.logEvent(Storage.SETTINGS_TAG, "settings changed")
                storage.run({ Reminders.arm(appContext, it, Instant.now()) }) {}
            }
            onStored(stored)
        }
    }

    /** Reads the settings page, the account signed in among it, then calls [onLoaded] on the main thread. */
    fun loadSettings(onLoaded: (Result<SettingsPage>) -> Unit) {
        storage.runFor(Storage.SETTINGS_TAG, {
            SettingsPage.load(it, selectedTagName, Instant.now(), ZoneId.systemDefault()).copy(account = SessionStore(it.device).load()?.summary())
        }, onLoaded)
    }

    /** Turns anonymous statistics [on] or off, then calls [onStored] on the main thread with whether that is stored. */
    fun turnStatistics(on: Boolean, onStored: (Boolean) -> Unit) {
        val now = System.currentTimeMillis()
        storage.runFor(Storage.SETTINGS_TAG, { AnonymousStatistics.turn(it, on, now) }) { stored ->
            stored.onSuccess { storage.logEvent(Storage.SETTINGS_TAG, if (on) "statistics on" else "statistics off") }
            onStored(stored.isSuccess)
        }
    }

    /** Sends the days of anonymous statistics that are due, when they are on (see [AnonymousStatistics]). */
    fun sendStatistics() = sendStatistics(storage)

    /** Reads the signed-in account, null when there is none, then calls [onLoaded] on the main thread. */
    fun loadAccount(onLoaded: (Result<AccountSummary?>) -> Unit) {
        storage.runFor(Storage.SETTINGS_TAG, { SessionStore(it.device).load()?.summary() }, onLoaded)
    }

    /**
     * Saves the passages chosen in onboarding and those added there by hand (see
     * [OnboardingStart]), then calls [onSaved] on the main thread.
     */
    fun savePassages(
        translationId: String, chosen: List<ChosenPassage>, added: List<AddedPassage>, onSaved: (Result<Unit>) -> Unit,
    ) {
        val now = System.currentTimeMillis()
        storage.run({ OnboardingStart.saveAll(it, translationId, chosen, added, now, selectedTagName) }) { saved -> onSaved(saved.map {}) }
    }

    /** Reads the live tags ([LiveTags]), then calls [onLoaded] on the main thread. */
    fun loadTags(onLoaded: (Result<List<Tag>>) -> Unit) {
        storage.runFor(Storage.PASSAGES_TAG, { LiveTags.of(it, selectedTagName) }, onLoaded)
    }

    /**
     * Saves a passage made in the passage editor, with the tags [tags] (see
     * [OnboardingStart.saveAdded]); then calls [onSaved] on the main thread.
     */
    fun saveNewPassage(translationId: String, chosen: ChosenPassage, tags: TagChoice, onSaved: (Result<Unit>) -> Unit) {
        val now = System.currentTimeMillis()
        storage.runFor(Storage.PASSAGES_TAG, { OnboardingStart.saveAdded(it, AddedPassage(translationId, chosen, tags), now, selectedTagName) }) { saved ->
            saved.onSuccess { storage.logEvent(Storage.PASSAGES_TAG, "passage added") }
            onSaved(saved.map {})
        }
    }

    /** Reads the saved passage [id], null when it is not there, then calls [onLoaded] on the main thread. */
    fun loadPassage(id: String, onLoaded: (Result<Passage?>) -> Unit) {
        storage.runFor(Storage.PASSAGES_TAG, { parts -> parts.passages.get(id)?.let(LevelRise.of(parts.settings.read())::shown) }, onLoaded)
    }

    /** Reads what the saved passage [id]'s history tells, then calls [onLoaded] on the main thread; null when it is gone. */
    fun loadPassageAbout(id: String, onLoaded: (Result<PassageAbout?>) -> Unit) {
        storage.runFor(Storage.PASSAGES_TAG, { PassageAbout.load(it, id, ZoneId.systemDefault()) }, onLoaded)
    }

    /**
     * Saves the passage editor's changes since it [opened] the saved passage [id], with the tags
     * [tags], its new tags made with it, whole or not at all; then calls [onSaved] on the main thread.
     * What changed meanwhile elsewhere, a sync too, stays. A passage deleted meanwhile stays deleted. It is trained at [level] from then on, when its history has
     * earned that level, and repeated every [repeatEveryDays] days, or not repeated when null. An
     * ESV passage's text is kept on the device as when it is added.
     */
    fun saveChangedPassage(
        id: String, opened: Passage, translationId: String, chosen: ChosenPassage, tags: TagChoice, level: PassageLevel?, repeatEveryDays: Int?,
        onSaved: (Result<Unit>) -> Unit,
    ) {
        storage.runFor(Storage.PASSAGES_TAG, { parts ->
            parts.inTransaction {
                val saved = parts.passages.get(id) ?: return@inTransaction false
                val text = chosen.text.orEmpty()
                val ownText = translationId == TranslationText.ESV && text.isNotEmpty() &&
                    PassageTextCache(parts).keepOwnText(id, chosen.address)
                parts.passages.save(SavedPassageEdit.changed(saved, opened, translationId, chosen.address, text, tags.save(parts, selectedTagName), level, repeatEveryDays, ownText))
                true
            }
        }) { saved ->
            saved.onSuccess { if (it) storage.logEvent(Storage.PASSAGES_TAG, "passage saved") }
            onSaved(saved.map {})
        }
    }

    /**
     * Stores that the saved passage [id] is trained at [level], when its history has earned it,
     * and nothing else; then calls [onSaved] on the main thread. A passage deleted meanwhile
     * stays deleted.
     */
    fun saveLevel(id: String, level: PassageLevel, onSaved: (Result<Unit>) -> Unit) {
        storage.runFor(Storage.PASSAGES_TAG, { parts ->
            parts.inTransaction {
                val saved = parts.passages.get(id) ?: return@inTransaction
                parts.passages.save(SavedPassageEdit.leveled(saved, level))
            }
        }) { saved -> onSaved(saved.map {}) }
    }

    /** Reads the saved passages as the passage list shows them, then calls [onLoaded] on the main thread. */
    fun loadPassages(onLoaded: (Result<SavedPassages>) -> Unit) {
        storage.runFor(Storage.PASSAGES_TAG, { PassageList.load(it, interfaceLanguage, selectedTagName, ZoneId.systemDefault()) }, onLoaded)
    }

    /** Reads what home shows, as of now in the phone's time zone, then calls [onLoaded] on the main thread. */
    fun loadHome(onLoaded: (Result<HomeSummary>) -> Unit) {
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        storage.run({ HomeSummary.load(it, now, zone) }, onLoaded)
    }

    /**
     * Hands [onLoaded] the messages for home the phone keeps, on the main thread, then asks bbh-api
     * for the current ones and hands those over too once kept. Offline, or with a server that has
     * none to give, the kept ones stay.
     */
    fun loadHomeMessages(onLoaded: (KeptMessages) -> Unit) {
        storage.run({ HomeMessages.kept(it.device) }) { kept ->
            kept.onSuccess(onLoaded)
            executor.run({ HomeMessages.fetch(api) }) { fetched ->
                fetched.onSuccess { served ->
                    storage.run({ HomeMessages.keepServed(it.device, served) }) { result -> result.onSuccess(onLoaded) }
                }.onFailure { Log.w(LOG_TAG, "Home messages not fetched", it) }
            }
        }
    }

    /** Closes the message for home [id] on this phone for good. */
    fun closeHomeMessage(id: String) {
        storage.run({ HomeMessages.close(it.device, id) }) {}
    }

    /** Reads what the stats screen shows, as of now in the phone's time zone, then calls [onLoaded] on the main thread. */
    fun loadStats(onLoaded: (Result<StatsSummary>) -> Unit) {
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        storage.run({ StatsSummary.load(it, interfaceLanguage, now, zone) }, onLoaded)
    }

    /** Reads the calendar's trained days in the phone's time zone, then calls [onLoaded] on the main thread. */
    fun loadCalendar(onLoaded: (Result<CalendarDays>) -> Unit) {
        val zone = ZoneId.systemDefault()
        storage.run({ CalendarDays.load(it, zone) }, onLoaded)
    }

    /** Reads what the calendar shows of [day], then calls [onLoaded] on the main thread. */
    fun loadDay(day: LocalDate, onLoaded: (Result<DaySummary>) -> Unit) {
        val zone = ZoneId.systemDefault()
        val now = System.currentTimeMillis()
        storage.run({ DaySummary.load(it, day, interfaceLanguage, zone, now) }, onLoaded)
    }

    /**
     * Plans a training session's tests, of the passages [passageIds] alone when any are given,
     * then calls [onPlanned] on the main thread.
     */
    fun planTraining(passageIds: List<String>, saved: SavedTraining?, onPlanned: (Result<TrainingPlan.Session>) -> Unit) {
        val now = System.currentTimeMillis()
        storage.runFor(Storage.TRAINING_TAG, { TrainingPlan.load(it, interfaceLanguage, now, ZoneId.systemDefault(), passageIds, saved) }, onPlanned)
    }

    /** Stores what training records, one result after another; a failed write is only logged. */
    private val trainingResults by lazy {
        TrainingResults.Queue { result, onStored ->
            val tag = TrainingResults.logTag(result)
            storage.runFor(tag, { TrainingResults.store(it, result) }) { stored ->
                stored.onFailure { Log.w(LOG_TAG, "Training result not stored", it) }
                stored.onSuccess {
                    storage.logEvent(tag, TrainingResults.logMessage(result))
                    // The first test trains the day, so its reminder has nothing more to say.
                    if (result !is TrainingResults.Ended) ReminderNotice.hide(appContext)
                }
                onStored()
            }
        }
    }

    /** Stores [result] after every result stored before it. */
    fun storeTraining(result: TrainingResults) = trainingResults.add(result)

    /**
     * Reads the summary of the training session [sessionId], once every result it recorded is
     * stored, and sets the next reminder; then calls [onLoaded] on the main thread.
     */
    fun loadFinish(sessionId: String, onLoaded: (Result<FinishSummary>) -> Unit) {
        trainingResults.whenStored {
            armReminders()
            sync.ask()
            val now = System.currentTimeMillis()
            storage.runFor(Storage.TRAINING_TAG, { FinishSummary.load(it, sessionId, interfaceLanguage, now, ZoneId.systemDefault()) }) { loaded ->
                onLoaded(loaded.map { it.copy(askNotifications = it.askNotifications && !notificationsGranted()) })
            }
        }
    }

    /** Whether notices may be shown: always on Android 12 and earlier, otherwise when the permission is granted. */
    fun notificationsGranted(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            appContext.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** Stores that the request to allow notifications was answered; a failed write is only logged. */
    fun notificationsAsked() {
        val now = System.currentTimeMillis()
        storage.run({ it.device.setNotificationsAskedAt(now) }) { stored ->
            stored.onFailure { Log.w(LOG_TAG, "Notification answer not stored", it) }
        }
    }

    /** Sync with the account for the whole process: when it runs, and what the settings row shows of it. */
    val sync: SyncDriver get() = syncDriver(appContext, storage)

    /** Syncs now, agreed or not, and says how it ended: the developer's row. */
    fun syncNow(onEnded: (AccountResult<Boolean>) -> Unit) = sync.now(onEnded)

    /**
     * Stores the person's answer to the question before the first sync; agreeing syncs at once. With
     * [other], what was answered of another account's records on the phone, they join this account or
     * leave the phone first, and sync is on only once that is done. [onGone] hears that they left, with
     * the settings the screens were built in.
     */
    fun chooseSync(choice: SyncChoice, other: OtherRecords?, onGone: () -> Unit) {
        val keep = {
            sync.choose(choice)
            storage.run({ it.device.setSyncChoice(choice) }) { stored ->
                stored.onFailure { Log.w(LOG_TAG, "Sync choice not stored", it) }
            }
        }
        val done = { result: Result<Unit> ->
            result.onFailure { Log.w(LOG_TAG, "Another account's records not handled", it) }
            if (result.isSuccess) {
                DataNews.tell()
                keep()
            }
        }
        when (other.takeIf { choice == SyncChoice.ON }) {
            null -> keep()
            OtherRecords.ADD -> storage.runFor(Storage.SYNC_TAG, { it.sync.forget() }, done)
            OtherRecords.REMOVE -> storage.removeOtherAccount { removed ->
                if (removed.isFailure) return@removeOtherAccount done(removed)
                val now = System.currentTimeMillis()
                storage.run({ SelectedTag.ensure(it, selectedTagName, now) }) { made ->
                    armReminders()
                    done(made.map { })
                    onGone()
                }
            }
        }
    }

    /** Whether the person signed in now is still to be asked about sync; on the main thread. */
    fun syncToAsk(onRead: (Boolean) -> Unit) {
        storage.run({ SessionStore(it.device).load() != null && it.device.syncChoice() == null }) { read ->
            onRead(read.getOrDefault(false))
        }
    }

    /**
     * What the question before the first sync says on this phone; the plain one while the phone does
     * not know the id of the account signed in: a sync itself stops before sending another account's
     * records, and the question is asked again. On the main thread.
     */
    fun loadSyncQuestion(onRead: (SyncQuestion) -> Unit) {
        storage.run({ parts ->
            val id = SessionStore(parts.device).load()?.accountId.orEmpty()
            if (id.isEmpty()) SyncQuestion() else SyncOwner.question(parts, id)
        }) { read -> onRead(read.getOrDefault(SyncQuestion())) }
    }

    /** Sets the next reminder alarm; a failed write is only logged. */
    fun armReminders() {
        storage.run({ Reminders.arm(appContext, it, Instant.now()) }) { armed ->
            armed.onFailure { Log.w(LOG_TAG, "Reminder not set", it) }
        }
    }

    /** Stores the levels taken on the finish screen, then calls [onStored] on the main thread; a failed write is only logged. */
    fun takeLevels(passageIds: List<String>, onStored: () -> Unit) {
        storage.runFor(Storage.TRAINING_TAG, { FinishSummary.takeLevels(it, passageIds) }) { stored ->
            stored.onFailure { Log.w(LOG_TAG, "Levels not taken", it) }
            stored.onSuccess { storage.logEvent(Storage.TRAINING_TAG, "levels taken") }
            onStored()
        }
    }

    /** Stores the train mode [id] as the active one, then calls [onStored] on the main thread; a failed write is only logged. */
    fun chooseTrainMode(id: String, onStored: () -> Unit) {
        storage.runFor(Storage.TRAINING_TAG, { HomeSummary.chooseTrainMode(it, id) }) { stored ->
            stored.onFailure { Log.w(LOG_TAG, "Active train mode not stored", it) }
            onStored()
        }
    }

    /** Reads the device log, newest first, then calls [onLoaded] on the main thread. */
    fun loadLog(onLoaded: (Result<List<LogEntry>>) -> Unit) {
        storage.runFor(Storage.SETTINGS_TAG, { it.log.newest() }, onLoaded)
    }

    /** Clears the device log, then calls [onCleared] on the main thread; a failed clear is only logged. */
    fun clearLog(onCleared: () -> Unit) {
        storage.runFor(Storage.SETTINGS_TAG, { it.log.clear() }) { cleared ->
            cleared.onFailure { Log.w(LOG_TAG, "Log not cleared", it) }
            onCleared()
        }
    }

    /** Makes the backup file of the whole state, then hands its address to [onReady] on the main thread. */
    fun saveBackup(onReady: (Result<Uri>) -> Unit) = BackupExport.start(storage, appContext, onReady)

    /** Restores the backup at [uri], then calls [onRestored] on the main thread. */
    fun restoreBackup(uri: Uri, onRestored: (Result<Unit>) -> Unit) =
        BackupRestore.start(storage, appContext, uri, System.currentTimeMillis(), onRestored)

    /** Reads the train modes page, then calls [onLoaded] on the main thread. */
    fun loadTrainModes(onLoaded: (Result<TrainModesPage>) -> Unit) {
        storage.runFor(Storage.SETTINGS_TAG, { TrainModesPage.load(it) }, onLoaded)
    }

    /** Makes the tag [name], or finds the saved one of that name, and sets it as the swipe tag; calls [onStored] on the main thread. */
    fun addSwipeTag(name: String, onStored: () -> Unit) {
        storage.runFor(Storage.SETTINGS_TAG, { SwipeTagAdd.add(it, name, selectedTagName) }) { stored ->
            stored.onFailure { Log.w(LOG_TAG, "Swipe tag not added", it) }
            stored.onSuccess { storage.logEvent(Storage.SETTINGS_TAG, "swipe tag added") }
            onStored()
        }
    }

    /** Reads the tags page, then calls [onLoaded] on the main thread. */
    fun loadTagPage(onLoaded: (Result<TagsPage>) -> Unit) {
        storage.runFor(Storage.SETTINGS_TAG, { TagsPage.load(it, selectedTagName) }, onLoaded)
    }

    /** Reads one tag's screen, then calls [onLoaded] on the main thread; null when the tag is gone. */
    fun loadTagDetail(id: String, onLoaded: (Result<TagDetail?>) -> Unit) {
        storage.runFor(Storage.SETTINGS_TAG, { TagDetail.load(it, id, selectedTagName) }, onLoaded)
    }

    /** Puts the tag on the passage, or takes it off; calls [onStored] on the main thread. */
    fun setPassageTagged(tagId: String, passageId: String, on: Boolean, onStored: () -> Unit) {
        storage.runFor(Storage.SETTINGS_TAG, { TagDetail.setTagged(it, tagId, passageId, on) }) { stored ->
            stored.onFailure { Log.w(LOG_TAG, "Passage tag not stored", it) }
            onStored()
        }
    }

    /** Adds a train mode named [name], then calls [onStored] on the main thread; a failed write is only logged. */
    fun addTrainMode(name: String, onStored: () -> Unit) {
        storage.runFor(Storage.SETTINGS_TAG, { TrainModesPage.add(it, name, System.currentTimeMillis()) }) { stored ->
            stored.onFailure { Log.w(LOG_TAG, "Train mode not added", it) }
            stored.onSuccess { storage.logEvent(Storage.SETTINGS_TAG, "train mode added") }
            onStored()
        }
    }

    /**
     * The train mode editor's reads, saves and deletes, one after another in the order they were
     * asked, so a save never lands after a later change or after a delete.
     */
    private val trainModeEdits = SerialQueue()

    /** Reads the train mode [id], then calls [onLoaded] on the main thread. */
    fun loadTrainMode(id: String, onLoaded: (Result<TrainModeEdit.Loaded?>) -> Unit) {
        trainModeEdits.add { onDone ->
            storage.runFor(Storage.SETTINGS_TAG, { TrainModeEdit.load(it, id, selectedTagName) }) { loaded ->
                onLoaded(loaded)
                onDone()
            }
        }
    }

    /**
     * Stores what changed in the train mode from [opened] to [edited], then calls [onStored] on the
     * main thread; what changed meanwhile elsewhere stays. A failed write is only logged.
     */
    fun saveTrainMode(opened: TrainMode, edited: TrainMode, onStored: () -> Unit) {
        trainModeEdits.add { onDone ->
            storage.runFor(Storage.SETTINGS_TAG, { TrainModeEdit.save(it, opened, edited) }) { stored ->
                stored.onFailure { Log.w(LOG_TAG, "Train mode not stored", it) }
                stored.onSuccess { storage.logEvent(Storage.SETTINGS_TAG, "train mode saved") }
                onStored()
                onDone()
            }
        }
    }

    /** Deletes the train mode [mode], then calls [onDeleted] on the main thread with whether it was deleted; a failed write is only logged. */
    fun deleteTrainMode(mode: TrainMode, onDeleted: (Boolean) -> Unit) {
        trainModeEdits.add { onDone ->
            storage.runFor(Storage.SETTINGS_TAG, { TrainModeEdit.delete(it, mode) }) { stored ->
                stored.onFailure { Log.w(LOG_TAG, "Train mode not deleted", it) }
                stored.onSuccess { if (it) storage.logEvent(Storage.SETTINGS_TAG, "train mode deleted") }
                onDeleted(stored.getOrDefault(false))
                onDone()
            }
        }
    }

    /** Stores the passage list's [order], then calls [onStored] on the main thread; a failed write is only logged. */
    fun chooseOrder(order: PassageOrder, onStored: () -> Unit) {
        storage.runFor(Storage.PASSAGES_TAG, { PassageList.chooseOrder(it, order) }) { stored ->
            stored.onFailure { Log.w(LOG_TAG, "Passage list order not stored", it) }
            onStored()
        }
    }

    /** Stores what the passage list hides, then calls [onStored] on the main thread; a failed write is only logged. */
    fun chooseFilter(filter: PassageFilter, onStored: () -> Unit) {
        storage.runFor(Storage.PASSAGES_TAG, { PassageList.chooseFilter(it, filter) }) { stored ->
            stored.onFailure { Log.w(LOG_TAG, "Passage list filter not stored", it) }
            onStored()
        }
    }

    /**
     * Stores whether the passage list shows the whole text of the passage [id], then calls
     * [onStored] on the main thread; a failed write is only logged.
     */
    fun showWholeText(id: String, whole: Boolean, onStored: () -> Unit) {
        storage.runFor(Storage.PASSAGES_TAG, { PassageList.showWholeText(it, id, whole) }) { stored ->
            stored.onFailure { Log.w(LOG_TAG, "Whole-text choice not stored", it) }
            onStored()
        }
    }

    /** Stores a swipe's [change] to the passage [id], then calls [onStored] on the main thread; a failed write is only logged. */
    fun changePassage(id: String, change: PassageChange, onStored: () -> Unit) {
        storage.runFor(Storage.PASSAGES_TAG, { PassageList.change(it, id, change) }) { stored ->
            stored.onFailure { Log.w(LOG_TAG, "Passage change not stored", it) }
            stored.onSuccess { storage.logEvent(Storage.PASSAGES_TAG, "passage changed") }
            onStored()
        }
    }

    /**
     * Joins the passages [firstId] and [otherId] into a new one ([PassageJoin]), then calls
     * [onJoined] on the main thread with it, or null when they can no longer be joined.
     */
    fun joinPassages(firstId: String, otherId: String, onJoined: (Result<Passage?>) -> Unit) {
        val now = System.currentTimeMillis()
        storage.runFor(Storage.PASSAGES_TAG, { PassageJoin.join(it, firstId, otherId, now) }) { joined ->
            joined.onSuccess { if (it != null) storage.logEvent(Storage.PASSAGES_TAG, "passages joined") }
            onJoined(joined)
        }
    }

    /** Asks for a sign-in code to be sent to [email], written in the interface language; [onResult] hears of it on the main thread. */
    fun requestEmailCode(email: String, onResult: (AccountResult<Unit>) -> Unit) =
        accounts.requestEmailCode(email, AppLanguage.of(interfaceLanguage.code), onResult)

    /**
     * Signs in with the [code] sent to [email], making the account when there is none; [onResult]
     * hears of it on the main thread.
     */
    fun logInWithEmailCode(email: String, code: String, onResult: (AccountResult<Unit>) -> Unit) =
        accounts.logInWithEmailCode(email, code, AppLanguage.of(interfaceLanguage.code), onResult)

    /**
     * Signs in with the [idToken] Google made for this app, making the account when there is none;
     * [onResult] hears of it on the main thread.
     */
    fun logInWithGoogle(idToken: String, onResult: (AccountResult<Unit>) -> Unit) =
        accounts.logInWithGoogle(idToken, AppLanguage.of(interfaceLanguage.code), onResult)

    /** Gives the signed-in account the name [name]; [onResult] hears on the main thread whether the server took it. */
    fun renameAccount(name: String, onResult: (AccountResult<Unit>) -> Unit) = accounts.rename(name, onResult)

    /** Signs out here and on the server; [onResult] hears of it on the main thread. */
    fun logOut(onResult: (AccountResult<Unit>) -> Unit) = accounts.logOut(onResult)

    /** Removes the account from the server, and the phone's data too when [wipePhone]; [onResult] hears of it on the main thread. */
    fun deleteAccount(wipePhone: Boolean, onResult: (AccountResult<Unit>) -> Unit) =
        accounts.deleteAccount(wipePhone, onResult)

    /** Removes [what] from the developer group; [onDone] hears on the main thread whether it was removed. */
    fun resetPhone(what: PhoneReset, onDone: (Boolean) -> Unit) {
        when (what) {
            PhoneReset.PASSAGES -> storage.removePassages { onDone(it.isSuccess) }
            PhoneReset.HISTORY -> storage.removeHistory {
                if (it.isSuccess) sync.historyRemoved()
                onDone(it.isSuccess)
            }
            PhoneReset.ALL -> accounts.resetAll { onDone(it is AccountResult.Done) }
        }
    }

    /**
     * Keeps a report of [text], with [email] for a reply when given, written on [screen], calls
     * [onKept] on the main thread, and once it is kept sends the waiting reports, so a phone that
     * is online sends it at once.
     */
    fun keepReport(text: String, email: String?, screen: String, onKept: (Result<Unit>) -> Unit) {
        val appVersion = AppVersion.build(appContext)
        val now = System.currentTimeMillis()
        // Written on the worker, so a report it refuses is a failure handed to onKept like a failed write.
        storage.run({ it.reports.keep(Report.write(text, email, screen, appVersion, AppVersion.android(), now)) }) { kept ->
            kept.onFailure { Log.w(LOG_TAG, "Report not kept", it) }
            onKept(kept)
            if (kept.isSuccess) sendReports(storage)
        }
    }

    /**
     * Hands [onLoaded] the suggestions on the main thread: those bbh-api serves, or the ones the
     * app ships when it does not answer (see [SuggestionList]).
     */
    fun loadSuggestions(onLoaded: (Result<Suggestions>) -> Unit) {
        val list = suggestions ?: run {
            val assets = appContext.assets
            val main = Handler(Looper.getMainLooper())
            SuggestionList(
                serve = { onAnswer -> executor.run({ SuggestionList.fetch(api) }, onAnswer) },
                ship = { onRead -> executor.run({ Suggestions.load(assets) }, onRead) },
                later = { millis, work -> main.postDelayed(work, millis) },
                report = { message, error -> Log.w(LOG_TAG, message, error) },
            ).also { suggestions = it }
        }
        list.load(onLoaded)
    }

    /**
     * The process's one request queue for the suggested passages' text from the API: the keys asked
     * for in one turn of the main thread go together, one request a translation, on a worker. Text
     * that could not come is fetched again after a pause and when the phone comes online (see
     * [textRequests]).
     */
    fun suggestionTextRequests(): Requests<SuggestionKey, SuggestionText> = suggestionTexts ?: run {
        val source = SuggestionTexts(api)
        val main = Handler(Looper.getMainLooper())
        val requests = Requests<SuggestionKey, SuggestionText>({ keys, onAnswer ->
            keys.groupBy { it.translationId }.forEach { (translationId, inTranslation) ->
                executor.run({ source.fetch(translationId, inTranslation.map { it.passageId }) }) { result ->
                    val found = result.getOrElse { error ->
                        Log.w(LOG_TAG, "Suggestion texts of $translationId not fetched", error)
                        emptyMap()
                    }
                    inTranslation.forEach { key -> onAnswer(key, found[key.passageId] ?: Fetched.Unavailable("not fetched")) }
                }
            }
        }, later = { main.post(it) }, afterPause = { main.postDelayed(it, Requests.PAUSE_MS) })
        suggestionTexts = requests
        requests
    }

    /**
     * The process's one [TextRequests]: text from the API, kept on the device as
     * [PassageTextCache] allows and taken from there when kept. Whenever the phone comes online,
     * also when the app starts online, waiting text is fetched again and the reports waiting on
     * the phone are sent.
     */
    fun textRequests(): TextRequests = texts ?: run {
        val source = TranslationText(api)
        // Held for the whole process: it holds the storage, never this instance.
        val storage = storage
        val main = Handler(Looper.getMainLooper())
        val requests = TextRequests(afterPause = { main.postDelayed(it, Requests.PAUSE_MS) }) { translationId, address, onAnswer ->
            storage.runFor(Storage.TRANSLATIONS_TAG, { parts ->
                val cache = PassageTextCache(parts)
                source.text(translationId, address, cache::get, cache::keep)
            }) { result ->
                result.onSuccess { storage.logEvent(Storage.TRANSLATIONS_TAG, "text answered") }
                onAnswer(
                    result.getOrElse { error ->
                        Log.w(LOG_TAG, "Text of $translationId not fetched", error)
                        TranslationText.Answer.Unavailable(error.toString())
                    },
                )
            }
        }
        appContext.getSystemService(ConnectivityManager::class.java)?.registerDefaultNetworkCallback(
            object : ConnectivityManager.NetworkCallback() {
                private var online = false

                override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                    val now = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                    if (now && !online) {
                        requests.retry()
                        suggestionTexts?.retry()
                        sendReports(storage)
                        // A sign-in whose name and email did not come learns them now.
                        AccountFlows(api, executor, storage, sharedNews).completeSummary()
                        syncDriver?.ask()
                        sendStatistics(storage)
                    }
                    online = now
                }

                override fun onLost(network: Network) {
                    online = false
                }
            },
            main,
        )
        texts = requests
        requests
    }

    private companion object {
        const val LOG_TAG = "AppData"

        /** One per process, so an activity started again shares the workers and the read suggestions. */
        private val executor: TaskExecutor by lazy { TaskExecutor.forApp() }
        private val sharedNews = AccountNews()

        private var syncDriver: SyncDriver? = null

        /**
         * The one [SyncDriver] of the process, made on first use: it follows the sign-in and the
         * person's choice, syncs a few seconds after a change made here, and tells the open screens
         * when the records were written, before the history comes, and after a sync that wrote
         * anything, which also sets the reminder again.
         */
        private fun syncDriver(appContext: Context, storage: Storage): SyncDriver = syncDriver ?: run {
            val main = Handler(Looper.getMainLooper())
            val flows = AccountFlows(api, executor, storage, sharedNews)
            val driver = SyncDriver(
                run = { goesOn, onHistoryLeft, onEnded ->
                    flows.sync(goesOn, { left -> main.post { onHistoryLeft(left) } }, { main.post { DataNews.tell() } }) { outcome ->
                        when (outcome) {
                            is AccountResult.Done -> {
                                storage.logEvent(Storage.SYNC_TAG, if (outcome.value) "synced, records written" else "synced")
                                if (outcome.value) {
                                    DataNews.tell()
                                    storage.run({ Reminders.arm(appContext, it, Instant.now()) }) { armed ->
                                        armed.onFailure { Log.w(LOG_TAG, "Reminder not set", it) }
                                    }
                                }
                            }
                            is AccountResult.Refused -> storage.logEvent(Storage.SYNC_TAG, "refused: ${outcome.status}")
                            is AccountResult.Unavailable -> storage.logEvent(Storage.SYNC_TAG, "stopped: ${outcome.reason}")
                        }
                        onEnded(outcome)
                        // Agreed before the phone knew whose records it holds: the question is asked again, from the sync row.
                        if (outcome == AccountResult.Unavailable(SyncOwner.OTHER_ACCOUNT)) {
                            storage.run({ it.device.forgetSync() }) { forgot -> if (forgot.isSuccess) syncDriver?.load(null, null) }
                        }
                    }
                },
                later = { delayMs, work -> main.postDelayed(work, delayMs) },
                clock = System::currentTimeMillis,
                keepSyncedAt = { at ->
                    storage.run({ it.device.setSyncedAt(at) }) {}
                    // The account has today's tests now, so the statistics leave today out.
                    sendStatistics(storage)
                },
            )
            syncDriver = driver
            storage.onLocalWrite = driver::soon
            val read = {
                storage.run({ it.device.syncChoice() to it.device.syncedAt() }) { stored ->
                    stored.onSuccess { (choice, at) -> driver.load(choice, at) }
                }
            }
            sharedNews.follow { read() }
            read()
            driver
        }
        private val api: ApiClient by lazy { ApiClient(ApiHost.URL) }
        private val reports: ReportQueue by lazy { ReportQueue(ReportSender(api)::send) }
        private var suggestions: SuggestionList? = null
        private var texts: TextRequests? = null
        private var suggestionTexts: Requests<SuggestionKey, SuggestionText>? = null

        /** Sends the days of anonymous statistics due in [storage], on a worker; those that could not go wait for the next try. */
        private fun sendStatistics(storage: Storage) {
            val now = System.currentTimeMillis()
            storage.run({ AnonymousStatistics.take(it, now) }) { taken ->
                val days = taken.getOrNull() ?: return@run
                executor.run({ AnonymousStatistics.send(api, days.days) }) { sent ->
                    if (sent.getOrDefault(false)) return@run
                    storage.run({ AnonymousStatistics.giveBack(it, days) }) { back ->
                        back.onFailure { Log.w(LOG_TAG, "Statistics not kept for the next try", it) }
                    }
                }
            }
        }

        /**
         * Sends the reports waiting in [storage] on a worker; one that cannot go now waits for the
         * next try. Here rather than on an instance, so the network callback that calls it for the
         * whole process never holds an activity.
         */
        private fun sendReports(storage: Storage) {
            storage.run({ parts -> reports.sendWaiting(parts.reports::oldest, parts.reports::remove) }) { result ->
                result.onFailure { Log.w(LOG_TAG, "Waiting reports not sent", it) }
            }
        }
    }
}
