package com.calmted.biblebyheart

import android.Manifest
import android.annotation.TargetApi
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.view.ViewTreeObserver
import android.view.WindowInsetsController
import android.window.BackEvent
import android.window.OnBackAnimationCallback
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import com.calmted.biblebyheart.account.AccountFlows
import com.calmted.biblebyheart.account.SessionStore
import com.calmted.biblebyheart.account.AccountForm
import com.calmted.biblebyheart.account.AccountResult
import com.calmted.biblebyheart.api.ApiClient
import com.calmted.biblebyheart.api.ApiHost
import com.calmted.biblebyheart.backup.BackupExport
import com.calmted.biblebyheart.backup.BackupRestore
import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageFilter
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.PassageOrder
import com.calmted.biblebyheart.data.ScriptureSize
import com.calmted.biblebyheart.data.SerialQueue
import com.calmted.biblebyheart.data.LiveTags
import com.calmted.biblebyheart.data.LogEntry
import com.calmted.biblebyheart.data.Settings
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.Tag
import com.calmted.biblebyheart.data.TaskExecutor
import com.calmted.biblebyheart.data.TrainMode
import com.calmted.biblebyheart.feedback.AppVersion
import com.calmted.biblebyheart.feedback.Report
import com.calmted.biblebyheart.feedback.ReportQueue
import com.calmted.biblebyheart.feedback.ReportSender
import com.calmted.biblebyheart.home.HomeSummary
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
import com.calmted.biblebyheart.reminders.Reminders
import com.calmted.biblebyheart.settings.PhoneReset
import com.calmted.biblebyheart.settings.SelectedTag
import com.calmted.biblebyheart.settings.TagDetail
import com.calmted.biblebyheart.settings.TagsPage
import com.calmted.biblebyheart.settings.SettingsPage
import com.calmted.biblebyheart.settings.SwipeTagAdd
import com.calmted.biblebyheart.settings.TrainModeEdit
import com.calmted.biblebyheart.settings.TrainModesPage
import com.calmted.biblebyheart.share.KnownTranslation
import com.calmted.biblebyheart.share.parseSharedPassage
import com.calmted.biblebyheart.stats.CalendarDays
import com.calmted.biblebyheart.stats.DaySummary
import com.calmted.biblebyheart.stats.StatsSummary
import com.calmted.biblebyheart.suggestions.SuggestionKey
import com.calmted.biblebyheart.suggestions.SuggestionText
import com.calmted.biblebyheart.suggestions.SuggestionTexts
import com.calmted.biblebyheart.suggestions.Suggestions
import com.calmted.biblebyheart.training.FinishSummary
import com.calmted.biblebyheart.training.SavedTraining
import com.calmted.biblebyheart.training.TrainingPlan
import com.calmted.biblebyheart.training.TrainingResults
import com.calmted.biblebyheart.translations.Fetched
import com.calmted.biblebyheart.translations.PassageTextCache
import com.calmted.biblebyheart.translations.Requests
import com.calmted.biblebyheart.translations.ShippedTranslations
import com.calmted.biblebyheart.translations.TextRequests
import com.calmted.biblebyheart.translations.TranslationText
import com.calmted.biblebyheart.ui.AppLanguage
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Navigator
import com.calmted.biblebyheart.ui.nav.NavigatorView
import com.calmted.biblebyheart.ui.nav.SavedStack
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Theme
import java.io.File
import java.lang.ref.WeakReference
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class MainActivity : Activity() {
    private lateinit var navigator: Navigator

    /** The screens the navigator was started with; set once the navigator exists. */
    private var appScreens: AppScreens? = null

    /** The route being found, at start or on a retry of the old data move; cancelled if the activity goes before it arrives. */
    private var routing: TaskExecutor.Task? = null

    /** The phone's first language, which may be one the interface is not in; null when it names none. */
    private var phoneLanguage: String? = null

    /** The stored look being read before the first frame; cancelled if the activity goes before it arrives. */
    private var readingLook: TaskExecutor.Task? = null

    /** The stack the system saved, kept while the look is read, so a save meanwhile does not lose it. */
    private var savedStack: Bundle? = null

    /** Takes the file the picker for a backup returns; set while the picker is open. */
    private var backupPick: ((Uri?) -> Unit)? = null

    override fun attachBaseContext(newBase: Context) {
        val locales = newBase.resources.configuration.locales
        phoneLanguage = if (locales.isEmpty) null else locales[0].language
        super.attachBaseContext(AppLanguage.wrap(newBase, look?.language))
    }

    /**
     * The person's language and theme apply from the first frame. Once this process has read them
     * they are known at once; otherwise the first frame waits while they are read on a worker,
     * and a chosen language other than the one the activity started in starts it again in it.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        live = WeakReference(this)
        armReminders()
        val clock = FrameClock.forApp()
        val root = NavigatorView(this, clock)
        setContentView(root)
        val stack = savedInstanceState?.getBundle(STACK)
        look?.let { return open(root, clock, it, stack) }
        savedStack = stack
        val release = holdFirstFrame(root)
        readingLook = storage().runFor(Storage.SETTINGS_TAG, { Look.of(it.settings.read()) }) { read ->
            readingLook = null
            read.onFailure { Log.w(LOG_TAG, "Look not read; the phone's language and theme apply", it) }
            val found = read.getOrNull()
            if (found != null) look = found
            val language = found?.language
            if (language != null && language.code != resources.configuration.locales[0].language) {
                recreate()
            } else {
                savedStack = null
                open(root, clock, found ?: Look(), stack)
                release()
            }
        }
    }

    /** Builds the screens in [look] and puts [stack] on [root], or the start's own route when there is none. */
    private fun open(root: NavigatorView, clock: FrameClock, look: Look, stack: Bundle?) {
        val theme = Theme.of(this, look.appearance, look.scriptureSize)
        val interfaceLanguage = BookNameLanguage.of(resources.configuration.locales[0].language) ?: BookNameLanguage.ENGLISH
        val screens = AppScreens(
            { theme }, clock, ::findRoute, ::copyNoteSeen,
            ShippedTranslations.inOrder(interfaceLanguage),
            interfaceLanguage,
            { ShippedTranslations.chosen(look?.defaultTranslationId, phoneLanguage) },
            ::loadSuggestions,
            textRequests(),
            suggestionTextRequests(),
            ::savePassages,
            ::loadTags,
            ::saveNewPassage,
            ::loadPassage,
            ::loadPassageAbout,
            ::saveChangedPassage,
            ::saveLevel,
            ::keepReport,
            { onLoaded -> storage().runFor(Storage.SETTINGS_TAG, { SessionStore(it.device).load()?.email ?: "" }, onLoaded) },
            { onLoaded -> loadPassages(interfaceLanguage, onLoaded) },
            ::chooseOrder,
            ::showWholeText,
            ::chooseFilter,
            ::changePassage,
            ::loadHome,
            ::chooseTrainMode,
            ::loadTrainModes,
            ::addTrainMode,
            ::loadTrainMode,
            ::saveTrainMode,
            ::deleteTrainMode,
            { passageIds, saved, onPlanned -> planTraining(interfaceLanguage, passageIds, saved, onPlanned) },
            trainingResults::add,
            { sessionId, onLoaded -> loadFinish(interfaceLanguage, sessionId, onLoaded) },
            ::takeLevels,
            ::answerNotifications,
            { onLoaded -> loadStats(interfaceLanguage, onLoaded) },
            ::loadCalendar,
            { day, onLoaded -> loadDay(interfaceLanguage, day, onLoaded) },
            { LocalDate.now() },
            { onLoaded -> storage().runFor(Storage.SETTINGS_TAG, { SettingsPage.load(it, selectedTagName()).copy(account = SessionStore(it.device).load()?.summary()) }, onLoaded) },
            ::changeSettings,
            // The activity that built the screens may have been replaced while the change was stored.
            { live?.get()?.takeUnless { it.isDestroyed }?.recreate() },
            ::loadLog,
            ::clearLog,
            { onReady -> BackupExport.start(storage(), this, onReady) },
            { onPicked -> pickBackup(onPicked) },
            { uri, onRestored -> BackupRestore.start(storage(), this, uri, System.currentTimeMillis(), onRestored) },
            ::addSwipeTag,
            ::loadTagPage,
            ::loadTagDetail,
            ::setPassageTagged,
            ::logIn,
            ::createAccount,
            ::requestPasswordReset,
            ::confirmPasswordReset,
            ::logOut,
            ::deleteAccount,
            ::resetPhone,
            ::joinPassages,
        )
        val restored = stack?.let { SavedStack.restore(it, screens) }
        if (restored != null) {
            start(root, screens, restored)
        } else {
            route(root, screens, look)
        }
        barsFor(theme)
    }

    /**
     * Dark bar icons on the light theme, light ones on the dark theme, set both ways, since the
     * chosen theme may differ from the phone's, which the window starts with.
     */
    private fun barsFor(theme: Theme) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val darkIcons = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            window.insetsController?.setSystemBarsAppearance(if (theme.isDark) 0 else darkIcons, darkIcons)
        } else {
            @Suppress("DEPRECATION")
            val darkIcons = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            val decor = window.decorView
            @Suppress("DEPRECATION")
            decor.systemUiVisibility = if (theme.isDark) {
                decor.systemUiVisibility and darkIcons.inv()
            } else {
                decor.systemUiVisibility or darkIcons
            }
        }
    }

    /**
     * Finds where a fresh start opens (see [StartRoute]) on a worker thread. No frame is drawn
     * until it is known, so the system's starting window stays up and the person never sees a
     * screen that is not theirs.
     */
    private fun route(root: NavigatorView, screens: AppScreens, shown: Look) {
        val release = holdFirstFrame(root)
        val oldFile = getDatabasePath(OldAppStorage.FILE_NAME)
        val now = System.currentTimeMillis()
        // The move can bring the old app's language and theme: the look is read again after it.
        routing = storage().run({ startRoute(it, oldFile, now) to Look.of(it.settings.read()) }) { found ->
            routing = null
            val moved = found.getOrNull()?.second
            if (moved != null && moved != shown) {
                look = moved
                recreate()
                return@run
            }
            release()
            start(root, screens, listOf(screens.first(StartRoute.of(found.map { it.first }))))
        }
    }

    /**
     * Keeps [root] from drawing until the returned function is called, or the activity goes: an
     * activity started again can keep the same window, which a hold left behind would keep from
     * ever drawing.
     */
    private fun holdFirstFrame(root: View): () -> Unit {
        var ready = false
        root.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (!ready) return false
                root.viewTreeObserver.removeOnPreDrawListener(this)
                return true
            }
        })
        val release = { ready = true }
        holds += release
        return release
    }

    /** The holds on the first frame, released when the activity goes. */
    private val holds = mutableListOf<() -> Unit>()

    /**
     * Stores [change] to the settings on a worker (see [SettingsPage.change]), keeps the look it
     * leaves for the activity built again, then calls [onStored] on the main thread.
     */
    private fun changeSettings(change: (Settings) -> Settings, onStored: (Result<Settings>) -> Unit) {
        storage().runFor(Storage.SETTINGS_TAG, { SettingsPage.change(it, change) }) { stored ->
            stored.onSuccess {
                look = Look.of(it)
                storage().logEvent(Storage.SETTINGS_TAG, "settings changed")
                // A reminder setting may have moved the next reminder, so the alarm is set again.
                storage().run({ Reminders.arm(applicationContext, it, Instant.now()) }) {}
            }
            onStored(stored)
        }
    }

    /** The person's interface language, null for the phone's, theme and scripture size. */
    private data class Look(
        val language: AppLanguage? = null,
        val appearance: Theme.Appearance = Theme.Appearance.SYSTEM,
        val scriptureSize: ScriptureSize = ScriptureSize.MEDIUM,
        val defaultTranslationId: String? = null,
    ) {
        companion object {
            fun of(settings: Settings) = Look(
                settings.language, settings.appearance, settings.scriptureSize, settings.defaultTranslationId,
            )
        }
    }

    /** Where the app opens, on a worker: the old app's data is moved, and «Selected» is made on the first start. */
    private fun startRoute(parts: Storage.Parts, oldFile: File, now: Long): StartRoute.Route {
        val route = StartRoute.find(parts, oldFile, now)
        SelectedTag.ensure(parts, selectedTagName(), now)
        return route
    }

    /** The built-in tag's name in the interface's language, as [com.calmted.biblebyheart.data.TagNames] shows it. */
    private fun selectedTagName(): String = getString(R.string.tag_selected_name)

    /** Moves the old app data on a worker, then hands [onFound] what it found, on the main thread. */
    private fun findRoute(onFound: (Result<StartRoute.Route>) -> Unit) {
        val oldFile = getDatabasePath(OldAppStorage.FILE_NAME)
        val now = System.currentTimeMillis()
        routing = storage().run({ startRoute(it, oldFile, now) }) { found ->
            routing = null
            onFound(found)
        }
    }

    /**
     * Remembers on a worker that the person went on from the note about the old app's daily
     * copy, so a later start does not show it again. A failed write only means the note comes
     * back once more.
     */
    private fun copyNoteSeen() {
        val now = System.currentTimeMillis()
        storage().run({ it.device.setCopyNoteSeenAt(now) }) {}
    }

    /**
     * Saves the passages chosen in onboarding and those added there by hand on a worker (see
     * [OnboardingStart]), then calls [onSaved] on the main thread.
     */
    private fun savePassages(
        translationId: String, chosen: List<ChosenPassage>, added: List<AddedPassage>, onSaved: (Result<Unit>) -> Unit,
    ) {
        val now = System.currentTimeMillis()
        storage().run({ OnboardingStart.saveAll(it, translationId, chosen, added, now, selectedTagName()) }) { saved -> onSaved(saved.map {}) }
    }

    /** Reads on a worker the live tags ([LiveTags]), then calls [onLoaded] on the main thread. */
    private fun loadTags(onLoaded: (Result<List<Tag>>) -> Unit) {
        storage().runFor(Storage.PASSAGES_TAG, { LiveTags.of(it, selectedTagName()) }, onLoaded)
    }

    /**
     * Saves on a worker a passage made in the passage editor, with the tags [tags] (see
     * [OnboardingStart.saveAdded]); then calls [onSaved] on the main thread.
     */
    private fun saveNewPassage(translationId: String, chosen: ChosenPassage, tags: TagChoice, onSaved: (Result<Unit>) -> Unit) {
        val now = System.currentTimeMillis()
        storage().runFor(Storage.PASSAGES_TAG, { OnboardingStart.saveAdded(it, AddedPassage(translationId, chosen, tags), now, selectedTagName()) }) { saved ->
            saved.onSuccess { storage().logEvent(Storage.PASSAGES_TAG, "passage added") }
            onSaved(saved.map {})
        }
    }

    /** Reads the saved passage [id] on a worker, null when it is not there, then calls [onLoaded] on the main thread. */
    private fun loadPassage(id: String, onLoaded: (Result<Passage?>) -> Unit) {
        storage().runFor(Storage.PASSAGES_TAG, { it.passages.get(id) }, onLoaded)
    }

    /** Reads on a worker what the saved passage [id]'s history tells, then calls [onLoaded] on the main thread; null when it is gone. */
    private fun loadPassageAbout(id: String, onLoaded: (Result<PassageAbout?>) -> Unit) {
        storage().runFor(Storage.PASSAGES_TAG, { PassageAbout.load(it, id) }, onLoaded)
    }

    /**
     * Saves on a worker the passage editor's changes to the saved passage [id], with the tags [tags],
     * its new tags made with it, whole or not at all; then calls [onSaved] on the main thread. A
     * passage deleted meanwhile stays deleted. It is trained at [level] from then on, when its history
     * has earned that level, and repeated every [repeatEveryDays] days, or not repeated when null. An ESV passage's text is kept on the device as when
     * it is added.
     */
    private fun saveChangedPassage(
        id: String, translationId: String, chosen: ChosenPassage, tags: TagChoice, level: PassageLevel?, repeatEveryDays: Int?,
        onSaved: (Result<Unit>) -> Unit,
    ) {
        storage().runFor(Storage.PASSAGES_TAG, { parts ->
            parts.inTransaction {
                val saved = parts.passages.get(id) ?: return@inTransaction false
                val text = chosen.text.orEmpty()
                val ownText = translationId == TranslationText.ESV && text.isNotEmpty() &&
                    PassageTextCache(parts).keepOwnText(id, chosen.address)
                parts.passages.save(SavedPassageEdit.changed(saved, translationId, chosen.address, text, tags.save(parts, selectedTagName()), level, repeatEveryDays, ownText))
                true
            }
        }) { saved ->
            saved.onSuccess { if (it) storage().logEvent(Storage.PASSAGES_TAG, "passage saved") }
            onSaved(saved.map {})
        }
    }

    /**
     * Stores on a worker that the saved passage [id] is trained at [level], when its history has
     * earned it, and nothing else; then calls [onSaved] on the main thread. A passage deleted
     * meanwhile stays deleted.
     */
    private fun saveLevel(id: String, level: PassageLevel, onSaved: (Result<Unit>) -> Unit) {
        storage().runFor(Storage.PASSAGES_TAG, { parts ->
            parts.inTransaction {
                val saved = parts.passages.get(id) ?: return@inTransaction
                parts.passages.save(SavedPassageEdit.leveled(saved, level))
            }
        }) { saved -> onSaved(saved.map {}) }
    }

    /** Reads the saved passages as the passage list shows them on a worker, then calls [onLoaded] on the main thread. */
    private fun loadPassages(interfaceLanguage: BookNameLanguage, onLoaded: (Result<SavedPassages>) -> Unit) {
        storage().runFor(Storage.PASSAGES_TAG, { PassageList.load(it, interfaceLanguage, selectedTagName()) }, onLoaded)
    }

    /** Reads what home shows on a worker, as of now in the phone's time zone, then calls [onLoaded] on the main thread. */
    private fun loadHome(onLoaded: (Result<HomeSummary>) -> Unit) {
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        storage().run({ HomeSummary.load(it, now, zone) }, onLoaded)
    }

    /** Reads what the stats screen shows on a worker, as of now in the phone's time zone, then calls [onLoaded] on the main thread. */
    private fun loadStats(interfaceLanguage: BookNameLanguage, onLoaded: (Result<StatsSummary>) -> Unit) {
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        storage().run({ StatsSummary.load(it, interfaceLanguage, now, zone) }, onLoaded)
    }

    private fun loadCalendar(onLoaded: (Result<CalendarDays>) -> Unit) {
        val zone = ZoneId.systemDefault()
        storage().run({ CalendarDays.load(it, zone) }, onLoaded)
    }

    private fun loadDay(interfaceLanguage: BookNameLanguage, day: LocalDate, onLoaded: (Result<DaySummary>) -> Unit) {
        val zone = ZoneId.systemDefault()
        val now = System.currentTimeMillis()
        storage().run({ DaySummary.load(it, day, interfaceLanguage, zone, now) }, onLoaded)
    }

    /**
     * Plans a training session's tests on a worker, of the passages [passageIds] alone when any
     * are given, then calls [onPlanned] on the main thread.
     */
    private fun planTraining(interfaceLanguage: BookNameLanguage, passageIds: List<String>, saved: SavedTraining?, onPlanned: (Result<TrainingPlan.Session>) -> Unit) {
        val now = System.currentTimeMillis()
        storage().runFor(Storage.TRAINING_TAG, { TrainingPlan.load(it, interfaceLanguage, now, passageIds, saved) }, onPlanned)
    }

    /**
     * Reads on a worker the summary of the training session [sessionId], once every result it
     * recorded is stored, then calls [onLoaded] on the main thread.
     */
    private fun loadFinish(interfaceLanguage: BookNameLanguage, sessionId: String, onLoaded: (Result<FinishSummary>) -> Unit) {
        trainingResults.whenStored {
            armReminders()
            val now = System.currentTimeMillis()
            storage().runFor(Storage.TRAINING_TAG, { FinishSummary.load(it, sessionId, interfaceLanguage, now, ZoneId.systemDefault()) }) { loaded ->
                onLoaded(loaded.map { it.copy(askNotifications = it.askNotifications && !notificationsGranted()) })
            }
        }
    }

    /** Whether notices may be shown: always on Android 12 and earlier, otherwise when the permission is granted. */
    private fun notificationsGranted(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /**
     * Stores on a worker that the request to allow notifications was answered, then asks for the
     * permission when it was allowed. A refused permission leaves reminders on with no notice shown.
     */
    private fun answerNotifications(allow: Boolean) {
        val now = System.currentTimeMillis()
        storage().run({ it.device.setNotificationsAskedAt(now) }) { stored ->
            stored.onFailure { Log.w(LOG_TAG, "Notification answer not stored", it) }
        }
        if (allow && !notificationsGranted()) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), NOTIFICATIONS_REQUEST)
        }
    }

    /** Sets the next reminder alarm on a worker; a failed write is only logged. */
    private fun armReminders() {
        storage().run({ Reminders.arm(applicationContext, it, Instant.now()) }) { armed ->
            armed.onFailure { Log.w(LOG_TAG, "Reminder not set", it) }
        }
    }

    /** Stores on a worker the levels taken on the finish screen, then calls [onStored] on the main thread; a failed write is only logged. */
    private fun takeLevels(passageIds: List<String>, onStored: () -> Unit) {
        storage().runFor(Storage.TRAINING_TAG, { FinishSummary.takeLevels(it, passageIds) }) { stored ->
            stored.onFailure { Log.w(LOG_TAG, "Levels not taken", it) }
            stored.onSuccess { storage().logEvent(Storage.TRAINING_TAG, "levels taken") }
            onStored()
        }
    }

    /** Stores what training records, one result after another on a worker; a failed write is only logged. */
    private val trainingResults by lazy {
        TrainingResults.Queue { result, onStored ->
            val now = System.currentTimeMillis()
            val tag = TrainingResults.logTag(result)
            storage().runFor(tag, { TrainingResults.store(it, result, now) }) { stored ->
                stored.onFailure { Log.w(LOG_TAG, "Training result not stored", it) }
                stored.onSuccess { storage().logEvent(tag, TrainingResults.logMessage(result)) }
                onStored()
            }
        }
    }

    /** Stores on a worker the train mode [id] as the active one, then calls [onStored] on the main thread; a failed write is only logged. */
    private fun chooseTrainMode(id: String, onStored: () -> Unit) {
        storage().runFor(Storage.TRAINING_TAG, { HomeSummary.chooseTrainMode(it, id) }) { stored ->
            stored.onFailure { Log.w(LOG_TAG, "Active train mode not stored", it) }
            onStored()
        }
    }

    /** Reads the device log on a worker, newest first, then calls [onLoaded] on the main thread. */
    private fun loadLog(onLoaded: (Result<List<LogEntry>>) -> Unit) {
        storage().runFor(Storage.SETTINGS_TAG, { it.log.newest() }, onLoaded)
    }

    /** Clears the device log on a worker, then calls [onCleared] on the main thread; a failed clear is only logged. */
    private fun clearLog(onCleared: () -> Unit) {
        storage().runFor(Storage.SETTINGS_TAG, { it.log.clear() }) { cleared ->
            cleared.onFailure { Log.w(LOG_TAG, "Log not cleared", it) }
            onCleared()
        }
    }

    /** Reads the train modes page on a worker, then calls [onLoaded] on the main thread. */
    private fun loadTrainModes(onLoaded: (Result<TrainModesPage>) -> Unit) {
        storage().runFor(Storage.SETTINGS_TAG, { TrainModesPage.load(it) }, onLoaded)
    }

    /** Makes the tag [name] on a worker, or finds the saved one of that name, and sets it as the swipe tag; calls [onStored] on the main thread. */
    private fun addSwipeTag(name: String, onStored: () -> Unit) {
        storage().runFor(Storage.SETTINGS_TAG, { SwipeTagAdd.add(it, name, selectedTagName()) }) { stored ->
            stored.onFailure { Log.w(LOG_TAG, "Swipe tag not added", it) }
            stored.onSuccess { storage().logEvent(Storage.SETTINGS_TAG, "swipe tag added") }
            onStored()
        }
    }

    /** Reads the tags page on a worker, then calls [onLoaded] on the main thread. */
    private fun loadTagPage(onLoaded: (Result<TagsPage>) -> Unit) {
        storage().runFor(Storage.SETTINGS_TAG, { TagsPage.load(it, selectedTagName()) }, onLoaded)
    }

    /** Reads one tag's screen on a worker, then calls [onLoaded] on the main thread; null when the tag is gone. */
    private fun loadTagDetail(id: String, onLoaded: (Result<TagDetail?>) -> Unit) {
        storage().runFor(Storage.SETTINGS_TAG, { TagDetail.load(it, id, selectedTagName()) }, onLoaded)
    }

    /** Puts the tag on the passage, or takes it off, on a worker; calls [onStored] on the main thread. */
    private fun setPassageTagged(tagId: String, passageId: String, on: Boolean, onStored: () -> Unit) {
        storage().runFor(Storage.SETTINGS_TAG, { TagDetail.setTagged(it, tagId, passageId, on) }) { stored ->
            stored.onFailure { Log.w(LOG_TAG, "Passage tag not stored", it) }
            onStored()
        }
    }

    /** Adds a train mode named [name] on a worker, then calls [onStored] on the main thread; a failed write is only logged. */
    private fun addTrainMode(name: String, onStored: () -> Unit) {
        storage().runFor(Storage.SETTINGS_TAG, { TrainModesPage.add(it, name, System.currentTimeMillis()) }) { stored ->
            stored.onFailure { Log.w(LOG_TAG, "Train mode not added", it) }
            stored.onSuccess { storage().logEvent(Storage.SETTINGS_TAG, "train mode added") }
            onStored()
        }
    }

    /**
     * The train mode editor's reads, saves and deletes, one after another in the order they were
     * asked, so a save never lands after a later change or after a delete.
     */
    private val trainModeEdits = SerialQueue()

    /** Reads the train mode [id] on a worker, then calls [onLoaded] on the main thread. */
    private fun loadTrainMode(id: String, onLoaded: (Result<TrainModeEdit.Loaded?>) -> Unit) {
        trainModeEdits.add { onDone ->
            storage().runFor(Storage.SETTINGS_TAG, { TrainModeEdit.load(it, id, selectedTagName()) }) { loaded ->
                onLoaded(loaded)
                onDone()
            }
        }
    }

    /** Stores on a worker the train mode [mode] as changed, then calls [onStored] on the main thread; a failed write is only logged. */
    private fun saveTrainMode(mode: TrainMode, onStored: () -> Unit) {
        trainModeEdits.add { onDone ->
            storage().runFor(Storage.SETTINGS_TAG, { TrainModeEdit.save(it, mode) }) { stored ->
                stored.onFailure { Log.w(LOG_TAG, "Train mode not stored", it) }
                stored.onSuccess { storage().logEvent(Storage.SETTINGS_TAG, "train mode saved") }
                onStored()
                onDone()
            }
        }
    }

    /** Deletes on a worker the train mode [mode], then calls [onDeleted] on the main thread with whether it was deleted; a failed write is only logged. */
    private fun deleteTrainMode(mode: TrainMode, onDeleted: (Boolean) -> Unit) {
        trainModeEdits.add { onDone ->
            storage().runFor(Storage.SETTINGS_TAG, { TrainModeEdit.delete(it, mode) }) { stored ->
                stored.onFailure { Log.w(LOG_TAG, "Train mode not deleted", it) }
                stored.onSuccess { if (it) storage().logEvent(Storage.SETTINGS_TAG, "train mode deleted") }
                onDeleted(stored.getOrDefault(false))
                onDone()
            }
        }
    }

    /** Stores on a worker the passage list's [order], then calls [onStored] on the main thread; a failed write is only logged. */
    private fun chooseOrder(order: PassageOrder, onStored: () -> Unit) {
        storage().runFor(Storage.PASSAGES_TAG, { PassageList.chooseOrder(it, order) }) { stored ->
            stored.onFailure { Log.w(LOG_TAG, "Passage list order not stored", it) }
            onStored()
        }
    }

    /** Stores on a worker what the passage list hides, then calls [onStored] on the main thread; a failed write is only logged. */
    private fun chooseFilter(filter: PassageFilter, onStored: () -> Unit) {
        storage().runFor(Storage.PASSAGES_TAG, { PassageList.chooseFilter(it, filter) }) { stored ->
            stored.onFailure { Log.w(LOG_TAG, "Passage list filter not stored", it) }
            onStored()
        }
    }

    /**
     * Stores on a worker whether the passage list shows the whole text of the passage [id], then
     * calls [onStored] on the main thread; a failed write is only logged.
     */
    private fun showWholeText(id: String, whole: Boolean, onStored: () -> Unit) {
        storage().runFor(Storage.PASSAGES_TAG, { PassageList.showWholeText(it, id, whole) }) { stored ->
            stored.onFailure { Log.w(LOG_TAG, "Whole-text choice not stored", it) }
            onStored()
        }
    }

    /** Stores on a worker a swipe's [change] to the passage [id], then calls [onStored] on the main thread; a failed write is only logged. */
    private fun changePassage(id: String, change: PassageChange, onStored: () -> Unit) {
        storage().runFor(Storage.PASSAGES_TAG, { PassageList.change(it, id, change) }) { stored ->
            stored.onFailure { Log.w(LOG_TAG, "Passage change not stored", it) }
            stored.onSuccess { storage().logEvent(Storage.PASSAGES_TAG, "passage changed") }
            onStored()
        }
    }

    /**
     * Joins on a worker the passage [otherId] into the passage [firstId] ([PassageJoin]), then calls
     * [onJoined] on the main thread with the first as stored, or null when either is gone.
     */
    private fun joinPassages(firstId: String, otherId: String, onJoined: (Result<Passage?>) -> Unit) {
        storage().runFor(Storage.PASSAGES_TAG, { PassageJoin.join(it, firstId, otherId) }) { joined ->
            joined.onSuccess { if (it != null) storage().logEvent(Storage.PASSAGES_TAG, "passages joined") }
            onJoined(joined)
        }
    }

    /** Signs in with [email] (or a user name) and [password]; [onResult] hears of it on the main thread. */
    private fun logIn(email: String, password: String, onResult: (AccountResult<Unit>) -> Unit) =
        AccountFlows(api, executor, storage()).logIn(email, password, onResult)

    /** Makes an account, which is not signed in until [logIn]; [onResult] hears of it on the main thread. */
    private fun createAccount(userName: String, email: String, password: String, onResult: (AccountResult<Unit>) -> Unit) =
        AccountFlows(api, executor, storage()).createAccount(userName, email, password, onResult)

    /** Asks for a reset link to [email]; [onResult] hears of it on the main thread. */
    private fun requestPasswordReset(email: String, onResult: (AccountResult<Unit>) -> Unit) =
        AccountFlows(api, executor, storage()).requestPasswordReset(email, onResult)

    /** Signs out here and on the server; [onResult] hears of it on the main thread. */
    private fun logOut(onResult: (AccountResult<Unit>) -> Unit) =
        AccountFlows(api, executor, storage()).logOut(onResult)

    /** Removes the account from the server, and the phone's data too when [wipePhone]; [onResult] hears of it on the main thread. */
    private fun deleteAccount(wipePhone: Boolean, onResult: (AccountResult<Unit>) -> Unit) =
        AccountFlows(api, executor, storage()).deleteAccount(wipePhone, onResult)

    /** Removes [what] from the developer group; [onDone] hears on the main thread whether it was removed. */
    private fun resetPhone(what: PhoneReset, onDone: (Boolean) -> Unit) {
        when (what) {
            PhoneReset.PASSAGES -> storage().removePassages { onDone(it.isSuccess) }
            PhoneReset.HISTORY -> storage().removeHistory { onDone(it.isSuccess) }
            PhoneReset.ALL -> AccountFlows(api, executor, storage()).resetAll { onDone(it is AccountResult.Done) }
        }
    }

    /** Sets a new password with the reset [code]; [onResult] hears of it on the main thread. */
    private fun confirmPasswordReset(code: String, password: String, onResult: (AccountResult<Unit>) -> Unit) =
        AccountFlows(api, executor, storage()).confirmPasswordReset(code, password, onResult)

    /**
     * Keeps a report of [text], with [email] for a reply when given, written on [screen] on a
     * worker, calls [onKept] on the main thread, and once it is kept sends the waiting reports, so a
     * phone that is online sends it at once.
     */
    private fun keepReport(text: String, email: String?, screen: String, onKept: (Result<Unit>) -> Unit) {
        val appVersion = AppVersion.build(this)
        val now = System.currentTimeMillis()
        val storage = storage()
        // Written on the worker, so a report it refuses is a failure handed to onKept like a failed write.
        storage.run({ it.reports.keep(Report.write(text, email, screen, appVersion, AppVersion.android(), now)) }) { kept ->
            kept.onFailure { Log.w(LOG_TAG, "Report not kept", it) }
            onKept(kept)
            if (kept.isSuccess) sendReports(storage)
        }
    }

    /**
     * Hands [onLoaded] the bundled suggestions: at once when this process has read them, else
     * read on a worker and handed over on the main thread.
     */
    private fun loadSuggestions(onLoaded: (Result<Suggestions>) -> Unit) {
        suggestions?.let { return onLoaded(Result.success(it)) }
        val assets = assets
        executor.run({ Suggestions.load(assets) }) { loaded ->
            loaded.onSuccess { suggestions = it }
            onLoaded(loaded)
        }
    }

    /**
     * The process's one request queue for the suggested passages' text from the API: the keys asked
     * for in one turn of the main thread go together, one request a translation, on a worker. Text
     * that could not come is fetched again when the phone comes online (see [textRequests]).
     */
    private fun suggestionTextRequests(): Requests<SuggestionKey, SuggestionText> = suggestionTexts ?: run {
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
        }, later = { main.post(it) })
        suggestionTexts = requests
        requests
    }

    /**
     * The process's one [TextRequests]: text from the API, kept on the device as
     * [PassageTextCache] allows and taken from there when kept. Whenever the phone comes online,
     * also when the app starts online, waiting text is fetched again and the reports waiting on
     * the phone are sent.
     */
    private fun textRequests(): TextRequests = texts ?: run {
        val source = TranslationText(api)
        // Held for the whole process: it holds the storage, never this activity.
        val storage = storage()
        val requests = TextRequests { translationId, address, onAnswer ->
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
        applicationContext.getSystemService(ConnectivityManager::class.java)?.registerDefaultNetworkCallback(
            object : ConnectivityManager.NetworkCallback() {
                private var online = false

                override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                    val now = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                    if (now && !online) {
                        requests.retry()
                        suggestionTexts?.retry()
                        sendReports(storage)
                    }
                    online = now
                }

                override fun onLost(network: Network) {
                    online = false
                }
            },
            Handler(Looper.getMainLooper()),
        )
        texts = requests
        requests
    }

    /** Puts [stack] on the display and lets back follow it. */
    private fun start(root: NavigatorView, screens: AppScreens, stack: List<Screen>) {
        navigator = Navigator(stack, root)
        screens.navigator = navigator
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // Registered only while there is a screen to go back to. At the root screen the
            // system handles back itself and can show its own leave-the-app animation.
            val callback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                backGesture(root)
            } else {
                OnBackInvokedCallback { navigator.back() }
            }
            val dispatcher = onBackInvokedDispatcher
            val follow = { canGoBack: Boolean ->
                if (canGoBack) {
                    dispatcher.registerOnBackInvokedCallback(
                        OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback,
                    )
                } else {
                    dispatcher.unregisterOnBackInvokedCallback(callback)
                }
            }
            navigator.onCanGoBackChanged = follow
            if (navigator.canGoBack) follow(true)
        }
        appScreens = screens
        openIncoming()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // Before the navigator exists, start opens the share once it does.
        if (::navigator.isInitialized) openIncoming()
    }

    /**
     * Opens what another app sent once: a password reset link opens the new password form with its
     * code; shared text opens the passage editor with the address and verse. The intent is replaced
     * by an empty one, so a recreate does not open it again. Anything else is ignored.
     */
    private fun openIncoming() {
        val screens = appScreens ?: return
        resetCodeOf(intent)?.let { code ->
            setIntent(Intent())
            navigator.push(screens.passwordReset())
            navigator.push(screens.passwordResetConfirm(code))
            return
        }
        val text = sharedTextOf(intent) ?: return
        setIntent(Intent())
        val known = ShippedTranslations.ALL.map { KnownTranslation(it.id, it.name, it.language) }
        navigator.push(screens.sharedPassage(parseSharedPassage(text, known)))
    }

    private fun sharedTextOf(intent: Intent): String? {
        if (intent.action != Intent.ACTION_SEND || intent.type?.startsWith("text/plain") != true) return null
        return intent.getStringExtra(Intent.EXTRA_TEXT)
    }

    private fun resetCodeOf(intent: Intent): String? {
        if (intent.action != Intent.ACTION_VIEW) return null
        val uri = intent.data ?: return null
        return AccountForm.resetLinkCode(uri.path, uri.getQueryParameter("code"))
    }

    override fun onDestroy() {
        routing?.cancel()
        readingLook?.cancel()
        holds.forEach { it() }
        super.onDestroy()
    }

    /**
     * Before the route is known there is no stack to save; the next start finds the route again.
     * While the look is read, the stack the system saved is saved again as it came.
     */
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (::navigator.isInitialized) {
            outState.putBundle(STACK, SavedStack.save(navigator.screens))
        } else {
            savedStack?.let { outState.putBundle(STACK, it) }
        }
    }

    /**
     * Back from Android 14 on: the gesture drags the top screen to the right by the distance the
     * finger has travelled away from the edge it started at, whichever edge that is, so the
     * screen always leaves the way it came in. The system decides on release whether it goes
     * back.
     */
    @TargetApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun backGesture(root: View) = object : OnBackAnimationCallback {
        private var startX = 0f
        private var fromRight = false

        override fun onBackStarted(event: BackEvent) {
            startX = event.touchX
            fromRight = event.swipeEdge == BackEvent.EDGE_RIGHT
        }

        override fun onBackProgressed(event: BackEvent) {
            val width = root.width
            if (width <= 0) return
            val away = if (fromRight) startX - event.touchX else event.touchX - startX
            navigator.dragBack(away.coerceAtLeast(0f) / width)
        }

        override fun onBackCancelled() = navigator.cancelBack()

        override fun onBackInvoked() {
            navigator.back()
        }
    }

    /**
     * Back before Android 13, where button and gesture both arrive as the back key. From 13 on
     * the system calls the registered callback instead. A key whose press was cancelled (the
     * system took it) does not go back.
     */
    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU &&
            keyCode == KeyEvent.KEYCODE_BACK && event.isTracking && !event.isCanceled &&
            ::navigator.isInitialized && navigator.back()
        ) {
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    private companion object {
        const val STACK = "navigator"
        const val LOG_TAG = "MainActivity"
        const val NOTIFICATIONS_REQUEST = 1

        /** One per process, so an activity started again shares the workers, the open database and the read suggestions. */
        private val executor: TaskExecutor by lazy { TaskExecutor.forApp() }
        private val api: ApiClient by lazy { ApiClient(ApiHost.URL) }
        private val reports: ReportQueue by lazy { ReportQueue(ReportSender(api)::send) }

        /**
         * Sends the reports waiting in [storage] on a worker; one that cannot go now waits for the
         * next try. Here rather than on the activity, so the network callback that calls it for the
         * whole process never holds an activity.
         */
        private fun sendReports(storage: Storage) {
            storage.run({ parts -> reports.sendWaiting(parts.reports::oldest, parts.reports::remove) }) { result ->
                result.onFailure { Log.w(LOG_TAG, "Waiting reports not sent", it) }
            }
        }

        /** The person's language and theme, once this process has read or stored them. */
        private var look: Look? = null

        /** The activity made last, which a changed language or theme builds again. */
        private var live: WeakReference<MainActivity>? = null
        private var suggestions: Suggestions? = null
        private var texts: TextRequests? = null
        private var suggestionTexts: Requests<SuggestionKey, SuggestionText>? = null

        /** The request code of the picker that chooses a backup to restore. */
        private const val REQUEST_PICK_BACKUP = 2
    }

    private fun storage(): Storage =
        Storage.forApp(this)

    /** Opens the system file picker for a backup; [onPicked] gets the file's address, or null when none was picked. */
    private fun pickBackup(onPicked: (Uri?) -> Unit) {
        backupPick = onPicked
        val pick = Intent(Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("*/*")
        startActivityForResult(pick, REQUEST_PICK_BACKUP)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode != REQUEST_PICK_BACKUP) return super.onActivityResult(requestCode, resultCode, data)
        val onPicked = backupPick
        backupPick = null
        onPicked?.invoke(if (resultCode == RESULT_OK) data?.data else null)
    }
}
