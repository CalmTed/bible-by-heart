package com.calmted.biblebyheart.settings

import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Toast
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.account.AccountHero
import com.calmted.biblebyheart.account.AccountNews
import com.calmted.biblebyheart.account.AccountResult
import com.calmted.biblebyheart.account.AccountSummary
import com.calmted.biblebyheart.backup.BackupShare
import com.calmted.biblebyheart.data.DataNews
import com.calmted.biblebyheart.data.ScriptureSize
import com.calmted.biblebyheart.data.LevelTarget
import com.calmted.biblebyheart.data.Settings
import com.calmted.biblebyheart.data.WeeklyMetric
import com.calmted.biblebyheart.feedback.AppVersion
import com.calmted.biblebyheart.feedback.ReportButton
import com.calmted.biblebyheart.reminders.ReminderNotice
import com.calmted.biblebyheart.reminders.ReminderTimeDialog
import com.calmted.biblebyheart.sync.SyncDriver
import com.calmted.biblebyheart.sync.SyncText
import com.calmted.biblebyheart.translations.ShippedTranslations
import com.calmted.biblebyheart.ui.Action
import com.calmted.biblebyheart.training.LevelRise
import com.calmted.biblebyheart.training.LevelTargetText
import com.calmted.biblebyheart.ui.AppLanguage
import com.calmted.biblebyheart.ui.art.Artwork
import com.calmted.biblebyheart.ui.art.ArtworkView
import com.calmted.biblebyheart.ui.art.BugIcon
import com.calmted.biblebyheart.ui.art.ChevronIcon
import com.calmted.biblebyheart.ui.art.RowIcons
import com.calmted.biblebyheart.ui.kit.BottomInset
import com.calmted.biblebyheart.ui.kit.Button
import com.calmted.biblebyheart.ui.kit.Chip
import com.calmted.biblebyheart.ui.kit.ChoiceDialog
import com.calmted.biblebyheart.ui.kit.ConfirmDialog
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.kit.NoteDialog
import com.calmted.biblebyheart.ui.kit.LegalLinks
import com.calmted.biblebyheart.ui.kit.ListRow
import com.calmted.biblebyheart.ui.kit.Fold
import com.calmted.biblebyheart.ui.kit.RowGroup
import com.calmted.biblebyheart.ui.kit.ScreenScroll
import com.calmted.biblebyheart.ui.kit.ScrollPosition
import com.calmted.biblebyheart.ui.kit.Toggle
import com.calmted.biblebyheart.ui.kit.TopInset
import com.calmted.biblebyheart.ui.kit.openWebLink
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.SeasonDay
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme
import kotlin.random.Random

/**
 * The settings, on one page of groups, each a card of rows with an icon at the start: on/off
 * settings switch in the row, a few choices are chips in the row, a longer list opens a dialog.
 *
 * It shows what [loadSettings] hands over, on the main thread. Each change shows at once and goes
 * to [changeSettings], one at a time and in order, which stores it and calls back on the main
 * thread. A changed language or theme is applied by [relook] once it is stored, which builds the
 * app again in it.
 *
 * The account under the title and what Reset all says of it follow [accountNews]: each change is
 * read again through [loadAccount].
 *
 * The feedback row and the bug both run [report].
 *
 * Signed in, the sync row under the account follows [sync]: off, it opens the question before the
 * first sync ([openSyncQuestion]); agreed, a tap opens the sync screen ([openSync]). Under it, while
 * the phone does not sync, the switch of anonymous statistics, stored by [turnStatistics].
 */
class SettingsScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    private val loadSettings: (onLoaded: (Result<SettingsPage>) -> Unit) -> Unit,
    private val changeSettings: (change: (Settings) -> Settings, onStored: (Result<Settings>) -> Unit) -> Unit,
    private val relook: () -> Unit,
    private val openTrainModes: () -> Unit,
    private val openTags: () -> Unit,
    private val openTranslation: () -> Unit,
    private val openSignIn: () -> Unit,
    private val openUser: () -> Unit,
    private val accountNews: AccountNews,
    private val loadAccount: (onLoaded: (Result<AccountSummary?>) -> Unit) -> Unit,
    private val tries: List<Action>,
    private val openLog: () -> Unit,
    private val saveBackup: (onReady: (Result<Uri>) -> Unit) -> Unit,
    private val pickBackup: (onPicked: (Uri?) -> Unit) -> Unit,
    private val restoreBackup: (uri: Uri, onRestored: (Result<Unit>) -> Unit) -> Unit,
    private val addSwipeTag: (name: String, onStored: () -> Unit) -> Unit,
    private val sync: SyncDriver,
    private val openSyncQuestion: () -> Unit,
    private val openSync: () -> Unit,
    private val turnStatistics: (on: Boolean, onStored: (Boolean) -> Unit) -> Unit,
    private val reset: (what: PhoneReset, onDone: (done: Boolean) -> Unit) -> Unit,
    val report: () -> Unit,
    private val restoredScrollY: Int = 0,
) : Screen() {
    private var parts: List<View> = emptyList()

    private val scrollPosition = ScrollPosition(restoredScrollY)

    /** The page as shown; null until it is loaded. */
    var page: SettingsPage? = null
        private set

    /** Changes waiting to be stored, in the order they were made. */
    private val waiting = ArrayDeque<Change>()
    private var storing = false

    /** A stored change changed the look; the app is built again once nothing waits. */
    private var relookDue = false

    /** Each control with how it shows the page, to show it again after a change. */
    private val shows = mutableListOf<(SettingsPage) -> Unit>()

    /** Where dialogs open; null until the view is built. */
    private var root: FrameLayout? = null

    /** A change to the settings; [relooks] when the app is built again once it is stored. */
    private class Change(val change: (Settings) -> Settings, val relooks: Boolean)

    override fun createView(context: Context): View {
        val theme = theme()
        val edge = theme.dp(Metrics.SCREEN_EDGE)
        val root = FrameLayout(context).apply { setBackgroundColor(theme.palette.background) }
        this.root = root
        val scroll = ScreenScroll(context).apply {
            id = SCROLL
            isVerticalScrollBarEnabled = false
        }
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(edge, theme.dp(TopInset.GAP), edge, theme.dp(BottomInset.GAP))
        }
        scrollPosition.attach(scroll)
        scroll.addView(column)
        root.addView(scroll, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        val title = Label(context, theme, TextStyle.TITLE).apply { setText(R.string.settings_title) }
        column.addView(ReportButton.titleRow(context, theme, clock, title, report))
        parts = listOf(column.getChildAt(0))

        // The window reaches under the navigation bar from Android 15 on: the last rows scroll clear of it.
        BottomInset.scrollClear(scroll)

        loadSettings { loaded ->
            loaded.fold(
                onSuccess = { show(column, it) },
                onFailure = { error ->
                    Log.e(LOG_TAG, "Settings not loaded", error)
                    column.addView(
                        Label(context, theme, TextStyle.BODY, theme.palette.attention).apply { setText(R.string.settings_not_loaded) },
                        spaced(theme, Metrics.SPACE_XL),
                    )
                },
            )
        }
        accountNews.follow(root) {
            loadAccount { loaded -> loaded.fold(::accountChanged) { Log.e(LOG_TAG, "Account not loaded", it) } }
        }
        // The sync row and what waits for a sync to be off follow each step of a sync.
        sync.news.follow(root) { page?.let { shown -> shows.forEach { it(shown) } } }
        // Settings a sync brought, or changed on a screen opened from here, show once the page is shown.
        DataNews.follow(root) {
            if (page != null) loadSettings { loaded -> loaded.fold(::pageChanged) { Log.e(LOG_TAG, "Settings not loaded", it) } }
        }
        return root
    }

    override fun parts(): List<View> = parts

    /** Shows [next], the page read again. */
    private fun pageChanged(next: SettingsPage) {
        if (page == null || page == next) return
        page = next
        shows.forEach { it(next) }
    }

    /** Shows the page with [account], the one signed in now; a page not loaded yet reads it itself. */
    private fun accountChanged(account: AccountSummary?) {
        val shown = page ?: return
        if (shown.account == account) return
        val next = shown.copy(account = account)
        page = next
        shows.forEach { it(next) }
    }

    /** Builds the groups for [loaded]. */
    private fun show(column: LinearLayout, loaded: SettingsPage) {
        page = loaded
        val context = column.context
        column.addView(
            accountBlock(context, loaded.account),
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = theme().dp(Metrics.SPACE_M)
            },
        )
        syncGroup(column)
        statisticsCard(column)
        group(
            column, R.string.settings_training,
            opens(context, RowIcons.of(RowIcons.SESSIONS, theme().palette.accent), R.string.settings_train_modes) { openTrainModes() },
            opens(context, RowIcons.of(RowIcons.TAG, theme().palette.accent), R.string.settings_tags) { openTags() },
            toggle(context, RowIcons.LEVEL, R.string.settings_auto_level_up, { it.autoLevelUp }) { s, on -> s.copy(autoLevelUp = on) },
            opens(
                context, RowIcons.of(RowIcons.LEVEL, theme().palette.accent), R.string.settings_level_target,
                enabled = { it.settings.autoLevelUp },
                value = { context.getString(R.string.settings_level_target_value, LevelRise.of(it.settings).target.number) },
            ) { chooseLevelTarget() },
            toggle(context, RowIcons.VIBRATION, R.string.settings_vibration, { it.haptics }) { s, on -> s.copy(haptics = on) },
            chips(
                context, RowIcons.TEXT_SIZE, R.string.settings_scripture_size,
                SIZES.map { "A" }, { SIZES.indexOfFirst { s -> s.first == it.scriptureSize } },
                relooks = true,
                spoken = SIZES.map { context.getString(it.second) },
                sizes = SIZES.map { it.first.sp },
            ) { s, i -> s.copy(scriptureSize = SIZES[i].first) },
        )
        group(
            column, R.string.settings_reminders,
            toggle(
                context, RowIcons.BELL, R.string.settings_remind_me,
                isOn = { it.reminders },
                line = R.string.settings_remind_me_line,
            ) { s, on -> s.copy(reminders = on) },
            toggle(context, RowIcons.CLOCK, R.string.settings_smart_time, { it.smartReminderTime }) { s, on ->
                s.copy(smartReminderTime = on)
            },
            opens(
                context, RowIcons.of(RowIcons.CLOCK, theme().palette.accent), R.string.settings_reminder_time,
                enabled = { !it.settings.smartReminderTime },
                value = { page -> "%02d:%02d".format(page.reminderTime.hour, page.reminderTime.minute) },
            ) { chooseReminderTime() },
        )
        group(
            column, R.string.settings_home,
            chips(
                context, RowIcons.BARS, R.string.settings_chart_shows,
                METRICS.map { context.getString(it.second) }, { METRICS.indexOfFirst { m -> m.first == it.weeklyMetric } },
                relooks = false,
            ) { s, i -> s.copy(weeklyMetric = METRICS[i].first) },
        )
        group(
            column, R.string.settings_passages,
            opens(context, RowIcons.of(RowIcons.BOOK, theme().palette.accent), R.string.settings_translation_default, value = { page ->
                page.settings.defaultTranslationId?.let { ShippedTranslations.of(it)?.name }
                    ?: context.getString(R.string.settings_translation_automatic)
            }) { openTranslation() },
            opens(context, RowIcons.of(RowIcons.TAG, theme().palette.accent), R.string.settings_swipe_tag, value = { page ->
                page.swipeTag?.name ?: context.getString(R.string.settings_swipe_tag_none)
            }) { chooseSwipeTag() },
        )
        group(
            column, R.string.settings_look,
            opens(
                context, RowIcons.of(RowIcons.GLOBE, theme().palette.accent), R.string.settings_language,
                subtitle = { page -> if (page.settings.language == null) context.getString(R.string.settings_language_phone) else null },
                value = { context.getString(R.string.settings_language_current) },
            ) { chooseLanguage() },
            chips(
                context, RowIcons.MOON, R.string.settings_theme,
                APPEARANCES.map { context.getString(it.second) }, { APPEARANCES.indexOfFirst { a -> a.first == it.appearance } },
                relooks = true,
            ) { s, i -> s.copy(appearance = APPEARANCES[i].first) },
        )
        group(
            column, R.string.settings_backup,
            opens(
                context, RowIcons.of(RowIcons.DOWNLOAD, theme().palette.accent), R.string.settings_backup_save,
                subtitle = { context.getString(R.string.settings_backup_save_line) },
            ) { saveBackupCopy() },
            opens(
                context, RowIcons.of(RowIcons.UPLOAD, theme().palette.accent), R.string.settings_restore,
                subtitle = { context.getString(R.string.settings_restore_line) },
            ) { pickRestoreFile() },
        )
        group(
            column, R.string.settings_about,
            opens(context, BugIcon.of(theme().palette.accent), R.string.settings_feedback, subtitle = {
                context.getString(R.string.settings_feedback_line)
            }) { report() },
            plain(context, RowIcons.INFO, R.string.app_name, AppVersion.line(context)),
            opens(context, RowIcons.of(RowIcons.SHIELD, theme().palette.accent), R.string.settings_privacy) { openLink(context, LegalLinks.privacy(context)) },
            opens(context, RowIcons.of(RowIcons.DOC, theme().palette.accent), R.string.settings_terms) { openLink(context, LegalLinks.TERMS) },
            opens(context, RowIcons.of(RowIcons.BOOK, theme().palette.accent), R.string.settings_esv) { showEsvNotice() },
            toggle(
                context, RowIcons.CODE, R.string.settings_developer_mode,
                isOn = { it.developerMode },
                onTurnOn = { askDeveloperPassword() },
            ) { s, on -> s.copy(developerMode = on) },
        )
        developerGroup(column, loaded.settings.developerMode)
        parts = (0 until column.childCount).map(column::getChildAt)
        scrollPosition.restoreAfterRows()
    }

    /** The ESV's notice, in its owner's words. */
    private fun showEsvNotice() {
        val host = root ?: return
        NoteDialog(host.context, theme(), clock, R.string.settings_esv, R.string.esv_notice).showIn(host)
    }

    /** Keeps the scroll position for the screen built again, such as after a change of language or theme. */
    override fun save(out: Bundle) = scrollPosition.save(out)

    /**
     * Makes the backup file and opens the share sheet with it. A failure says so in a toast; the
     * share sheet opens once the file is ready, and nothing is shared without the person's choice.
     */
    private fun saveBackupCopy() {
        val host = root ?: return
        val context = host.context
        saveBackup { made ->
            made.fold(
                onSuccess = { uri -> BackupShare.open(context, uri) },
                onFailure = { error ->
                    Log.e(LOG_TAG, "Backup not made", error)
                    Toast.makeText(context, R.string.settings_backup_failed, Toast.LENGTH_LONG).show()
                },
            )
        }
    }

    /** Opens the file picker; a file chosen is asked about before anything is replaced. */
    private fun pickRestoreFile() {
        pickBackup { uri -> if (uri != null) confirmRestore(uri) }
    }

    /** Asks before the state is replaced by the backup at [uri]: the replace cannot be undone. */
    private fun confirmRestore(uri: Uri) {
        val host = root ?: return
        ConfirmDialog(
            host.context, theme(), clock,
            R.string.settings_restore_title, R.string.settings_restore_text,
            R.string.settings_restore_confirm, Button.Kind.DANGER,
        ) { restoreNow(uri) }.showIn(host)
    }

    /**
     * Restores the backup at [uri]. On success the app is built again, so every screen shows the
     * restored state; a failure says so, and the state stays as it was.
     */
    private fun restoreNow(uri: Uri) {
        val host = root ?: return
        val context = host.context
        restoreBackup(uri) { restored ->
            restored.fold(
                onSuccess = { relook() },
                onFailure = { error ->
                    Log.e(LOG_TAG, "Backup not restored", error)
                    Toast.makeText(context, R.string.settings_restore_failed, Toast.LENGTH_LONG).show()
                },
            )
        }
    }

    /** A developer row that opens something to try. */
    private fun tryRow(context: Context, label: Int, run: () -> Unit) =
        opens(context, RowIcons.of(RowIcons.CODE, theme().palette.accent), label) { run() }

    /** Posts the reminder notification now, or says that notifications are off for the app. */
    private fun tryReminder(context: Context) {
        if (context.getSystemService(NotificationManager::class.java).areNotificationsEnabled()) {
            ReminderNotice.show(context, page?.settings?.language)
        } else {
            Toast.makeText(context, R.string.settings_try_reminder_off, Toast.LENGTH_SHORT).show()
        }
    }

    /** Syncs with the account now, agreed or not, and says how it ended. */
    private fun trySync(context: Context) {
        sync.now { outcome ->
            val text = when (outcome) {
                is AccountResult.Done -> context.getString(if (outcome.value) R.string.settings_try_sync_wrote else R.string.settings_try_sync_done)
                is AccountResult.Refused -> context.getString(R.string.settings_try_sync_stopped, "${outcome.status} ${outcome.message}")
                is AccountResult.Unavailable -> context.getString(R.string.settings_try_sync_stopped, outcome.reason)
            }
            Toast.makeText(context, text, Toast.LENGTH_LONG).show()
        }
    }

    /** Asks a day and builds the app again in the look of its season. */
    private fun trySeason() {
        val host = root ?: return
        SeasonDayDialog(host.context, theme(), clock) { day ->
            SeasonDay.tried = day
            relook()
        }.showIn(host)
    }

    /** The developer rows, shown only while developer mode is on. */
    private fun developerGroup(column: LinearLayout, on: Boolean) {
        val context = column.context
        val box = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        RowGroup.addTo(
            box, theme(), context.getString(R.string.settings_developer),
            listOf(
                opens(context, RowIcons.of(RowIcons.DOC, theme().palette.accent), R.string.settings_log) { openLog() },
                resetRow(
                    context, R.string.settings_remove_passages, { context.getString(R.string.settings_remove_passages_line) },
                    PhoneReset.PASSAGES,
                ),
                // The account would bring the history back with the next sync.
                resetRow(
                    context, R.string.settings_remove_history,
                    { page ->
                        context.getString(if (syncing(page)) R.string.settings_remove_history_syncing else R.string.settings_remove_history_line)
                    },
                    PhoneReset.HISTORY,
                    enabled = { page -> !syncing(page) },
                ),
                resetRow(context, R.string.settings_reset_all, { page ->
                    context.getString(if (page.account != null) R.string.settings_reset_all_line_account else R.string.settings_reset_all_line)
                }, PhoneReset.ALL),
            ),
        )
        RowGroup.addTo(
            box, theme(), context.getString(R.string.settings_try),
            tries.map { tryRow(context, it.label, it.run) } +
                opens(
                    context, RowIcons.of(RowIcons.CODE, theme().palette.accent), R.string.settings_try_season,
                    value = { SeasonDay.tried?.toString() },
                ) { trySeason() } +
                tryRow(context, R.string.settings_try_reminder) { tryReminder(context) } +
                tryRow(context, R.string.settings_try_sync) { trySync(context) },
        )
        val fold = Fold(context, clock, box, open = on)
        column.addView(fold)
        shows += { page -> fold.show(page.settings.developerMode) }
    }

    /** A developer row that removes [what] once asked, while [enabled]. */
    private fun resetRow(
        context: Context,
        title: Int,
        subtitle: (SettingsPage) -> String,
        what: PhoneReset,
        enabled: (SettingsPage) -> Boolean = { true },
    ) = opens(context, RowIcons.of(RowIcons.CODE, theme().palette.accent), title, subtitle = subtitle, enabled = enabled) { confirmReset(what) }

    /** Whether the phone syncs with the account signed in on [page]. */
    private fun syncing(page: SettingsPage): Boolean = page.account != null && sync.state.agreed

    /** The sync row in a group of its own under the account, shown while signed in. */
    private fun syncGroup(column: LinearLayout) {
        val context = column.context
        val box = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        val row = opens(
            context, RowIcons.of(RowIcons.SYNC, theme().palette.accent), R.string.settings_sync,
            subtitle = { SyncText.line(context, sync.state) },
        ) { if (sync.state.agreed) openSync() else openSyncQuestion() }
        RowGroup.addTo(box, theme(), context.getString(R.string.settings_account), listOf(row))
        val fold = Fold(context, clock, box, open = page?.account != null)
        column.addView(fold)
        shows += { page -> fold.show(page.account != null) }
    }

    /**
     * The switch of anonymous statistics, in a card of its own under the sync row. It goes while the
     * phone syncs, as nothing is sent then.
     */
    private fun statisticsCard(column: LinearLayout) {
        val context = column.context
        val theme = theme()
        val card = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        RowGroup.asCard(card, theme)
        card.addView(
            switchRow(context, RowIcons.BARS, R.string.settings_statistics, R.string.settings_statistics_line, { it.statistics }, ::switchStatistics),
        )
        val box = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        box.addView(card, spaced(theme, Metrics.SPACE_XXL))
        val fold = Fold(context, clock, box, open = page?.let(::syncing) == false)
        column.addView(fold)
        shows += { page -> fold.show(!syncing(page)) }
    }

    /** Shows the statistics switched at once and stores it; the page is read again when that fails. */
    private fun switchStatistics(on: Boolean) {
        val shown = page ?: return
        val next = shown.copy(statistics = on)
        page = next
        shows.forEach { it(next) }
        turnStatistics(on) { stored ->
            if (!stored) loadSettings { loaded -> loaded.onSuccess(::pageChanged) }
        }
    }

    /**
     * Asks once before [what] is removed: none of it can be undone. Reset all names the account
     * when one is signed in, as it is deleted from the server too. A failure says so, and nothing
     * changed; a success builds the app again through [reset]'s caller.
     */
    private fun confirmReset(what: PhoneReset) {
        val host = root ?: return
        val signedIn = page?.account != null
        val (title, text, confirm) = when (what) {
            PhoneReset.PASSAGES -> Triple(R.string.settings_remove_passages_title, R.string.settings_remove_passages_text, R.string.settings_remove_confirm)
            PhoneReset.HISTORY -> Triple(
                R.string.settings_remove_history_title,
                if (signedIn) R.string.settings_remove_history_text_account else R.string.settings_remove_history_text,
                R.string.settings_remove_confirm,
            )
            PhoneReset.ALL -> Triple(
                R.string.settings_reset_all_title,
                if (signedIn) R.string.settings_reset_all_text_account else R.string.settings_reset_all_text,
                R.string.settings_reset_confirm,
            )
        }
        ConfirmDialog(host.context, theme(), clock, title, text, confirm, Button.Kind.DANGER) {
            reset(what) { done ->
                if (!done) {
                    val failed = if (what == PhoneReset.ALL && signedIn) R.string.settings_reset_failed else R.string.settings_remove_failed
                    Toast.makeText(host.context, failed, Toast.LENGTH_LONG).show()
                }
            }
        }.showIn(host)
    }

    /**
     * Asks the number puzzle before developer mode turns on. A right answer turns it on; a wrong one
     * says so and leaves it off.
     */
    private fun askDeveloperPassword() {
        val host = root ?: return
        val number = DeveloperPassword.newNumber(Random.Default)
        DeveloperPasswordDialog(host.context, theme(), clock, number) { right ->
            if (right) {
                change(Change({ it.copy(developerMode = true) }, relooks = false))
            } else {
                Toast.makeText(host.context, R.string.settings_developer_wrong, Toast.LENGTH_SHORT).show()
            }
        }.showIn(host)
    }

    /** A group: its heading and a card of [rows] with a hairline between them. */
    private fun group(column: LinearLayout, heading: Int, vararg rows: View) {
        RowGroup.addTo(column, theme(), column.context.getString(heading), rows.toList())
    }

    /** A row with [icon] at its start. */
    private fun row(context: Context, icon: Artwork, title: Int): ListRow =
        RowGroup.row(context, theme(), icon, context.getString(title))

    /** A row that only says something. */
    private fun plain(context: Context, icon: String, title: Int, subtitle: String): View =
        row(context, RowIcons.of(icon, theme().palette.accent), title).apply { this.subtitle = subtitle }

    /** A row with a switch for the setting [isOn] reads and [set] sets. A tap anywhere on the row switches it. */
    private fun toggle(
        context: Context,
        icon: String,
        title: Int,
        isOn: (Settings) -> Boolean,
        onTurnOn: (() -> Unit)? = null,
        line: Int? = null,
        set: (Settings, Boolean) -> Settings,
    ): View = switchRow(context, icon, title, line, { isOn(it.settings) }) { next ->
        if (next && onTurnOn != null) onTurnOn() else change(Change({ set(it, next) }, relooks = false))
    }

    /** A row with a switch that shows what [isOn] reads; a tap anywhere on the row hands [turn] what it turns to. */
    private fun switchRow(
        context: Context,
        icon: String,
        title: Int,
        line: Int?,
        isOn: (SettingsPage) -> Boolean,
        turn: (Boolean) -> Unit,
    ): View {
        val on = page?.let(isOn) ?: false
        val toggle = Toggle(context, theme(), clock, on)
        val row = row(context, RowIcons.of(icon, theme().palette.accent), title).apply {
            setTrailing(toggle)
            line?.let { this.subtitle = context.getString(it) }
            setOnClickListener {
                page?.let { shown -> turn(!isOn(shown)) }
            }
            // The row is the touch target, so it tells screen readers it is a switch and whether it is on.
            accessibilityDelegate = object : View.AccessibilityDelegate() {
                override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
                    super.onInitializeAccessibilityNodeInfo(host, info)
                    info.className = android.widget.Switch::class.java.name
                    info.isCheckable = true
                    info.isChecked = toggle.isOn
                }
            }
        }
        shows += { page -> toggle.isOn = isOn(page) }
        return row
    }

    /**
     * A row with the chips [names] under it, the one [chosen] gives filled; a tap on a chip stores what
     * [set] makes of it. [spoken] names the chips for a screen reader when they show something else,
     * and [sizes] gives each chip's text size in sp.
     */
    private fun chips(
        context: Context,
        icon: String,
        title: Int,
        names: List<String>,
        chosen: (Settings) -> Int,
        relooks: Boolean,
        spoken: List<String> = names,
        sizes: List<Float>? = null,
        set: (Settings, Int) -> Settings,
    ): View {
        val theme = theme()
        val edge = theme.dp(Metrics.SCREEN_EDGE)
        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, theme.dp(Metrics.SPACE_L))
        }
        box.addView(row(context, RowIcons.of(icon, theme.palette.accent), title))
        val line = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            isBaselineAligned = false
            setPadding(edge, 0, edge, 0)
        }
        val chips = names.mapIndexed { i, name ->
            Chip(context, theme, clock, theme.palette.background).apply {
                text = name
                contentDescription = spoken[i]
                sizes?.let { textSize = it[i] }
                maxLines = 1
                setOnClickListener {
                    val settings = page?.settings ?: return@setOnClickListener
                    if (chosen(settings) != i) change(Change({ set(it, i) }, relooks))
                }
            }.also {
                line.addView(it, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (i > 0) marginStart = theme.dp(Metrics.SPACE_S)
                })
            }
        }
        box.addView(line)
        val select = { page: SettingsPage ->
            val index = chosen(page.settings)
            chips.forEachIndexed { i, chip -> chip.isSelected = i == index }
        }
        page?.let(select)
        shows += select
        return box
    }

    /** A row that opens a choice, with the [value] chosen and a chevron at its end. */
    private fun opens(
        context: Context,
        icon: Artwork,
        title: Int,
        subtitle: (SettingsPage) -> String? = { null },
        enabled: (SettingsPage) -> Boolean = { true },
        value: (SettingsPage) -> String? = { null },
        open: () -> Unit,
    ): View {
        val theme = theme()
        val valueLabel = Label(context, theme, TextStyle.BODY, theme.palette.textSecond)
        val end = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(valueLabel)
            addView(ArtworkView(context, ChevronIcon.of(theme.palette.textSecond, forward = true), theme.dp(CHEVRON)))
        }
        val row = row(context, icon, title).apply {
            setTrailing(end)
            setOnClickListener { if (page?.let(enabled) == true) open() }
        }
        val fill = { page: SettingsPage ->
            row.subtitle = subtitle(page)
            val text = value(page)
            valueLabel.text = text
            valueLabel.visibility = if (text == null) View.GONE else View.VISIBLE
            row.alpha = if (enabled(page)) 1f else DISABLED_ALPHA
        }
        page?.let(fill)
        shows += fill
        return row
    }

    /** Opens the picker for the time reminders come at when it is set by hand; it shows 24-hour time, as the row does. */
    private fun chooseReminderTime() {
        val shown = page ?: return
        val host = root ?: return
        val at = shown.settings.reminderTime
        ReminderTimeDialog(host.context, theme(), clock, at) { time ->
            if (time != at) change(Change({ it.copy(reminderTime = time) }, relooks = false))
        }.showIn(host)
    }

    /** Shows the translation new passages start in as [id] (null for automatic), chosen on the page it opens. */
    fun translationChosen(id: String?) {
        val shown = page ?: return
        val next = shown.copy(settings = shown.settings.copy(defaultTranslationId = id))
        page = next
        shows.forEach { it(next) }
    }

    /** The tags a swipe can put, none, and a new tag typed by hand, which becomes the swipe tag. */
    fun chooseSwipeTag() {
        if (page == null) return
        // Read again first: the tags may have changed on another screen since the page was built,
        // and a tag no passage carries any longer must not be offered.
        loadSettings { loaded ->
            loaded.fold(
                onSuccess = { next ->
                    page = next
                    shows.forEach { redo -> redo(next) }
                    askSwipeTag(next)
                },
                onFailure = { error -> Log.e(LOG_TAG, "Settings not loaded", error) },
            )
        }
    }

    /** The dialog of [chooseSwipeTag], offering what [shown] holds. */
    private fun askSwipeTag(shown: SettingsPage) {
        val host = root?.takeIf { it.isAttachedToWindow } ?: return
        val context = host.context
        val options = listOf(context.getString(R.string.settings_swipe_tag_none)) +
            shown.swipeTags.map { it.name } + context.getString(R.string.passage_editor_new_tag)
        val chosen = shown.swipeTag?.let { tag -> shown.swipeTags.indexOf(tag) + 1 } ?: 0
        ChoiceDialog(context, theme(), clock, R.string.settings_swipe_tag, options, chosen) { i ->
            when (i) {
                options.lastIndex -> NewTagDialog(context, theme(), clock) { storeSwipeTag(it) }.showIn(host)
                else -> {
                    val id = if (i == 0) null else shown.swipeTags[i - 1].id
                    if (id != shown.swipeTag?.id) change(Change({ it.copy(swipeTagId = id) }, relooks = false))
                }
            }
        }.showIn(host)
    }

    /** Stores a new swipe tag named [name], then shows the page again with it. */
    private fun storeSwipeTag(name: String) {
        addSwipeTag(name) {
            loadSettings { loaded ->
                loaded.onSuccess { next ->
                    page = next
                    shows.forEach { redo -> redo(next) }
                }
            }
        }
    }

    /** How far levels rise by themselves, the same choice the finish screen asks for after the first rise. */
    fun chooseLevelTarget() {
        val shown = page ?: return
        val host = root ?: return
        val context = host.context
        val options = LevelTarget.entries.map { LevelTargetText.choice(context.resources, it) }
        val chosen = shown.settings.levelTarget ?: LevelTarget.UNCHOSEN
        ChoiceDialog(context, theme(), clock, R.string.level_target_title, options, chosen.ordinal) { i ->
            change(Change({ it.copy(levelTarget = LevelTarget.entries[i]) }, relooks = false))
        }.showIn(host)
    }

    /** The phone's language, and each of the two the app speaks, in its own name. */
    fun chooseLanguage() {
        val shown = page ?: return
        val host = root ?: return
        val context = host.context
        val options = listOf(context.getString(R.string.settings_language_phone)) + LANGUAGES.map { context.getString(it.second) }
        val chosen = shown.settings.language?.let { language -> LANGUAGES.indexOfFirst { it.first == language } + 1 } ?: 0
        ChoiceDialog(context, theme(), clock, R.string.settings_language, options, chosen) { i ->
            val language = if (i == 0) null else LANGUAGES[i - 1].first
            if (language != shown.settings.language) change(Change({ it.copy(language = language) }, relooks = true))
        }.showIn(host)
    }

    /** Shows [change] at once and stores it after the changes before it. */
    private fun change(change: Change) {
        val shown = page ?: return
        val next = shown.copy(settings = change.change(shown.settings))
        page = next
        shows.forEach { it(next) }
        waiting.addLast(change)
        store()
    }

    /** Stores the waiting changes one at a time; one that changes the look builds the app again once stored. */
    private fun store() {
        if (storing) return
        val next = waiting.removeFirstOrNull() ?: return
        storing = true
        changeSettings(next.change) { stored ->
            storing = false
            stored.onFailure { Log.w(LOG_TAG, "Setting not stored", it) }
            if (stored.isSuccess && next.relooks) relookDue = true
            if (waiting.isNotEmpty()) {
                store()
            } else if (relookDue) {
                relookDue = false
                relook()
            }
        }
    }

    private fun openLink(context: Context, url: String) = openWebLink(context, url)

    /**
     * What stands under the title: the signed-in account, which opens its screen, or a way to log
     * in. It changes with the page's account, [first] shown until then.
     */
    private fun accountBlock(context: Context, first: AccountSummary?): View {
        val holder = FrameLayout(context)
        var shown = first
        fun fill() {
            val account = shown
            holder.removeAllViews()
            if (account == null) {
                holder.addView(
                    Chip(context, theme(), clock).apply {
                        setText(R.string.settings_account_login)
                        setOnClickListener { openSignIn() }
                    },
                    FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT),
                )
            } else {
                holder.addView(
                    AccountHero(context, theme(), clock, account, account.hiddenEmail) { openUser() },
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL,
                    ),
                )
            }
        }
        fill()
        shows += { page ->
            if (page.account != shown) {
                shown = page.account
                fill()
            }
        }
        return holder
    }

    private fun spaced(theme: Theme, topDp: Int) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
    ).apply { topMargin = theme.dp(topDp) }

    private companion object {
        const val SCROLL = 1
        const val CHEVRON = 20
        const val LOG_TAG = "Settings"
        const val DISABLED_ALPHA = 0.4f

        val METRICS = listOf(
            WeeklyMetric.VERSES to R.string.settings_chart_verses,
            WeeklyMetric.MINUTES to R.string.settings_chart_minutes,
            WeeklyMetric.SESSIONS to R.string.settings_chart_sessions,
        )

        /** The three "A" chips, each with its size name for a screen reader. */
        private val SIZES = listOf(
            ScriptureSize.SMALL to R.string.settings_scripture_size_small,
            ScriptureSize.MEDIUM to R.string.settings_scripture_size_medium,
            ScriptureSize.LARGE to R.string.settings_scripture_size_large,
        )

        private val APPEARANCES = listOf(
            Theme.Appearance.SYSTEM to R.string.settings_theme_system,
            Theme.Appearance.LIGHT to R.string.settings_theme_light,
            Theme.Appearance.DARK to R.string.settings_theme_dark,
        )

        /** Each language in its own name, so a person who cannot read the other one still finds theirs. */
        private val LANGUAGES = listOf(
            AppLanguage.ENGLISH to R.string.settings_language_english,
            AppLanguage.UKRAINIAN to R.string.settings_language_ukrainian,
        )
    }
}
