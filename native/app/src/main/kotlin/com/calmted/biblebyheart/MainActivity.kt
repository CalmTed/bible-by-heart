package com.calmted.biblebyheart

import android.Manifest
import android.annotation.TargetApi
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.WindowInsetsController
import android.window.BackEvent
import android.window.OnBackAnimationCallback
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import com.calmted.biblebyheart.account.GoogleOutcome
import com.calmted.biblebyheart.account.GoogleSignIn
import com.calmted.biblebyheart.data.AppData
import com.calmted.biblebyheart.data.ScriptureSize
import com.calmted.biblebyheart.data.Settings
import com.calmted.biblebyheart.data.TaskExecutor
import com.calmted.biblebyheart.share.KnownTranslation
import com.calmted.biblebyheart.share.parseSharedPassage
import com.calmted.biblebyheart.translations.ShippedTranslations
import com.calmted.biblebyheart.ui.AppLanguage
import com.calmted.biblebyheart.ui.kit.DayFollower
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Navigator
import com.calmted.biblebyheart.ui.nav.NavigatorView
import com.calmted.biblebyheart.ui.nav.SavedStack
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Palette
import com.calmted.biblebyheart.ui.theme.SeasonDay
import com.calmted.biblebyheart.ui.theme.Theme
import java.lang.ref.WeakReference
import java.time.LocalDate

/**
 * The one activity: its lifecycle, the look it opens in, what other apps send it and the back
 * gesture. Every disk and network call a screen asks for goes through [AppData].
 */
class MainActivity : Activity() {
    private lateinit var navigator: Navigator

    /** The disk and network calls, built once the interface language is set on this activity. */
    private val data by lazy { AppData(this) }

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
        data.armReminders()
        val clock = FrameClock.forApp()
        val root = NavigatorView(this, clock)
        setContentView(root)
        // Easter's red comes and goes with the day, also while the app stays open.
        addContentView(DayFollower(this, ::followSeason), ViewGroup.LayoutParams(0, 0))
        val stack = savedInstanceState?.getBundle(STACK)
        look?.let { return open(root, clock, it, stack) }
        savedStack = stack
        val release = holdFirstFrame(root)
        readingLook = data.readSettings { read ->
            readingLook = null
            read.onFailure { Log.w(LOG_TAG, "Look not read; the phone's language and theme apply", it) }
            val found = read.getOrNull()?.let(Look::of)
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
        shownTheme = theme
        val data = data
        val screens = AppScreens(
            { theme }, clock, ::findRoute, data::copyNoteSeen,
            ShippedTranslations.inOrder(data.interfaceLanguage),
            data.interfaceLanguage,
            { newPassageTranslation(look) },
            data::loadSuggestions,
            data.textRequests(),
            data.suggestionTextRequests(),
            data::savePassages,
            data::loadTags,
            data::saveNewPassage,
            data::loadPassage,
            data::loadPassageAbout,
            data::saveChangedPassage,
            data::saveLevel,
            data::keepReport,
            data::loadPassages,
            data::chooseOrder,
            data::showWholeText,
            data::chooseFilter,
            data::changePassage,
            data::loadHome,
            data::loadHomeMessages,
            data::closeHomeMessage,
            data::chooseTrainMode,
            data::loadTrainModes,
            data::addTrainMode,
            data::loadTrainMode,
            data::saveTrainMode,
            data::deleteTrainMode,
            data::planTraining,
            data::storeTraining,
            data::loadFinish,
            data::takeLevels,
            ::answerNotifications,
            data::loadStats,
            data::loadCalendar,
            data::loadDay,
            { LocalDate.now() },
            data::loadSettings,
            ::changeSettings,
            // The activity that built the screens may have been replaced while the change was stored.
            {
                // The look as stored now: a restore, a reset or records that left change it too, not only the settings page.
                data.readSettings { read ->
                    read.onSuccess { Companion.look = Look.of(it) }
                    live?.get()?.takeUnless { it.isDestroyed }?.recreate()
                }
            },
            data::loadLog,
            data::clearLog,
            data::saveBackup,
            ::pickBackup,
            data::restoreBackup,
            data::addSwipeTag,
            data::loadTagPage,
            data::loadTagDetail,
            data::setPassageTagged,
            data::requestEmailCode,
            data::logInWithEmailCode,
            ::logInWithGoogle,
            data.accountNews,
            data::loadAccount,
            data::renameAccount,
            data::logOut,
            data::deleteAccount,
            data::resetPhone,
            data::joinPassages,
            data.sync,
            data::chooseSync,
            data::syncToAsk,
            data::loadSyncQuestion,
            data::turnStatistics,
        )
        val restored = stack?.let { SavedStack.restore(it, screens) }
        if (restored != null) {
            start(root, screens, restored, opens = false)
        } else {
            route(root, screens, look)
        }
        barsFor(theme)
    }

    /** The theme the screens were built in; null until they are. */
    private var shownTheme: Theme? = null

    /** On a new day, builds the app again when its colors are no longer the day's. */
    private fun followSeason() {
        val shown = shownTheme ?: return
        if (shown.palette != Palette.of(shown.isDark, SeasonDay.get())) recreate()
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
        routing = data.findStart { found ->
            routing = null
            val moved = found.getOrNull()?.second?.let(Look::of)
            if (moved != null && moved != shown) {
                look = moved
                recreate()
                return@findStart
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

    /** Stores [change] to the settings and keeps the look it leaves for the activity built again; [onStored] hears on the main thread. */
    private fun changeSettings(change: (Settings) -> Settings, onStored: (Result<Settings>) -> Unit) {
        data.changeSettings(change) { stored ->
            stored.onSuccess { look = Look.of(it) }
            onStored(stored)
        }
    }

    /**
     * The translation a new passage starts in, from the settings as last stored (a change on the
     * settings page applies at once), else from [opened], the look the screens were built in.
     */
    private fun newPassageTranslation(opened: Look): String {
        val current = Companion.look ?: opened
        return ShippedTranslations.chosen(current.defaultTranslationId, current.language, phoneLanguage)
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

    /** Moves the old app data on a worker, then hands [onFound] what it found, on the main thread. */
    private fun findRoute(onFound: (Result<StartRoute.Route>) -> Unit) {
        routing = data.findRoute { found ->
            routing = null
            onFound(found)
        }
    }

    /**
     * Stores that the request to allow notifications was answered, then asks for the permission
     * when it was allowed. A refused permission leaves reminders on with no notice shown.
     */
    private fun answerNotifications(allow: Boolean) {
        data.notificationsAsked()
        if (allow && !data.notificationsGranted()) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), NOTIFICATIONS_REQUEST)
        }
    }

    /** Puts [stack] on the display, its top opened anew when [opens], and lets back follow it. */
    private fun start(root: NavigatorView, screens: AppScreens, stack: List<Screen>, opens: Boolean = true) {
        navigator = Navigator(stack, root, opens)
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
     * Opens what another app sent once: shared text opens the passage editor with the address and
     * verse. The intent is replaced by an empty one, so a recreate does not open it again. Anything
     * else is ignored: a link to the site only brings the app to the front as it is.
     */
    private fun openIncoming() {
        val screens = appScreens ?: return
        val text = sharedTextOf(intent) ?: return
        setIntent(Intent())
        val known = ShippedTranslations.ALL.map { KnownTranslation(it.id, it.name, it.language) }
        navigator.push(screens.sharedPassage(parseSharedPassage(text, known)))
    }

    private fun sharedTextOf(intent: Intent): String? {
        if (intent.action != Intent.ACTION_SEND || intent.type?.startsWith("text/plain") != true) return null
        return intent.getStringExtra(Intent.EXTRA_TEXT)
    }

    /** Opening the app, and coming back to it, syncs once the person agreed, or sends the statistics they turned on. */
    override fun onStart() {
        super.onStart()
        data.sync.ask()
        data.sendStatistics()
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

    /** Opens Google's sign-in sheet and signs in with what it gives; [onEnded] hears of it on the main thread. */
    private fun logInWithGoogle(onEnded: (GoogleOutcome) -> Unit) = GoogleSignIn(this).ask { answer ->
        when (answer) {
            is GoogleSignIn.Answer.Token -> data.logInWithGoogle(answer.idToken) { onEnded(GoogleOutcome.of(it)) }
            is GoogleSignIn.Answer.Ended -> onEnded(answer.outcome)
        }
    }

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

    private companion object {
        const val STACK = "navigator"
        const val LOG_TAG = "MainActivity"
        const val NOTIFICATIONS_REQUEST = 1

        /** The request code of the picker that chooses a backup to restore. */
        const val REQUEST_PICK_BACKUP = 2

        /** The person's language and theme, once this process has read or stored them. */
        var look: Look? = null

        /** The activity made last, which a changed language or theme builds again. */
        var live: WeakReference<MainActivity>? = null
    }
}
