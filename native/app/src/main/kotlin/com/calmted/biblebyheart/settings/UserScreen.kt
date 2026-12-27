package com.calmted.biblebyheart.settings

import android.content.Context
import android.util.Log
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Toast
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.account.AccountHero
import com.calmted.biblebyheart.account.AccountNews
import com.calmted.biblebyheart.account.AccountResult
import com.calmted.biblebyheart.account.AccountSummary
import com.calmted.biblebyheart.ui.art.Artwork
import com.calmted.biblebyheart.ui.art.FieldIcons
import com.calmted.biblebyheart.ui.art.RowIcons
import com.calmted.biblebyheart.ui.kit.BottomInset
import com.calmted.biblebyheart.ui.kit.RowGroup
import com.calmted.biblebyheart.ui.kit.ScreenScroll
import com.calmted.biblebyheart.ui.kit.TopInset
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * The signed-in account: its picture, name and email, then change the name, sign out and delete
 * account. It shows what [loadAccount] reads, again each time [news] tells of a change. The rows
 * run through [rename], [logOut] and [deleteAccount]; once signed out it goes on through [left],
 * told whether the phone's data went too.
 */
class UserScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    private val news: AccountNews,
    private val loadAccount: (onLoaded: (Result<AccountSummary?>) -> Unit) -> Unit,
    private val rename: (name: String, onResult: (AccountResult<Unit>) -> Unit) -> Unit,
    private val logOut: (onResult: (AccountResult<Unit>) -> Unit) -> Unit,
    private val deleteAccount: (wipePhone: Boolean, onResult: (AccountResult<Unit>) -> Unit) -> Unit,
    private val left: (phoneWiped: Boolean) -> Unit,
) : Screen() {
    private var parts: List<View> = emptyList()

    /** Where the dialogs open; set when the view is built. */
    private var root: FrameLayout? = null

    /** Holds the account's picture, name and email. */
    private var hero: FrameLayout? = null

    /** The account as shown; null until it is read. */
    private var account: AccountSummary? = null

    /** A call was made and its answer has not come yet, so no other starts. */
    private var waiting = false

    override fun createView(context: Context): View {
        val theme = theme()
        val edge = theme.dp(Metrics.SCREEN_EDGE)
        val root = FrameLayout(context).apply { setBackgroundColor(theme.palette.background) }
        this.root = root
        val scroll = ScreenScroll(context).apply {
            isVerticalScrollBarEnabled = false
        }
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(edge, theme.dp(TopInset.GAP), edge, theme.dp(BottomInset.GAP))
        }
        scroll.addView(column)
        // The window reaches under the navigation bar from Android 15 on: the last rows scroll clear of it.
        BottomInset.scrollClear(scroll)
        root.addView(scroll, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        val hero = FrameLayout(context)
        this.hero = hero
        column.addView(
            hero,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = theme.dp(Metrics.SPACE_XL)
            },
        )
        val accent = theme.palette.accent
        val rows = listOf(
            row(context, FieldIcons.person(accent), R.string.account_name_change, R.string.account_name_change_line) { askName() },
            row(context, RowIcons.of(RowIcons.UPLOAD, accent), R.string.settings_log_out, R.string.settings_log_out_line) {
                call(R.string.settings_account_failed, logOut) { left(false) }
            },
            row(context, RowIcons.of(RowIcons.TRASH, accent), R.string.settings_delete_account, R.string.settings_delete_account_line) { confirmDelete() },
        )
        RowGroup.addTo(column, theme, context.getString(R.string.settings_account), rows)
        parts = (0 until column.childCount).map(column::getChildAt)
        news.follow(root) { read() }
        return root
    }

    override fun parts(): List<View> = parts

    private fun read() = loadAccount { loaded ->
        loaded.fold(
            onSuccess = { next ->
                // Signed out by something else than a row here, as when the screen was built again
                // before the answer came. A row's own answer leaves by itself.
                if (next != null) show(next) else if (!waiting) left(false)
            },
            onFailure = { Log.e(LOG_TAG, "Account not loaded", it) },
        )
    }

    private fun show(next: AccountSummary) {
        if (next == account) return
        account = next
        val holder = hero ?: return
        holder.removeAllViews()
        holder.addView(AccountHero(holder.context, theme(), clock, next, next.email))
    }

    private fun row(context: Context, icon: Artwork, title: Int, line: Int, run: () -> Unit): View =
        RowGroup.row(context, theme(), icon, context.getString(title)).apply {
            subtitle = context.getString(line)
            setOnClickListener { run() }
        }

    /** Opens the question for a new name; the old one stays shown until the server has taken the new one. */
    private fun askName() {
        if (waiting) return
        val host = root ?: return
        val shown = account ?: return
        AccountNameDialog(host.context, theme(), clock, shown.userName) { name ->
            call(R.string.account_name_failed, { onResult -> rename(name, onResult) }) {}
        }.showIn(host)
    }

    /** The question before the account is deleted, with the choice of the phone's data too. */
    private fun confirmDelete() {
        if (waiting) return
        val host = root ?: return
        DeleteAccountDialog(host.context, theme(), clock) { wipePhone ->
            call(R.string.settings_account_failed, { onResult -> deleteAccount(wipePhone, onResult) }) { left(wipePhone) }
        }.showIn(host)
    }

    /** Runs [start] unless another call waits for its answer, then [done]; one that did not work says [failed]. */
    private fun call(failed: Int, start: (onResult: (AccountResult<Unit>) -> Unit) -> Unit, done: () -> Unit) {
        val context = root?.context ?: return
        if (waiting) return
        waiting = true
        start { outcome ->
            waiting = false
            if (outcome is AccountResult.Done) {
                done()
            } else {
                Toast.makeText(context, failed, Toast.LENGTH_LONG).show()
                // The server may have ended the session with its answer.
                read()
            }
        }
    }

    private companion object {
        const val LOG_TAG = "User"
    }
}
