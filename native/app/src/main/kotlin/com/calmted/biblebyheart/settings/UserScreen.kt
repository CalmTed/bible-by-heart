package com.calmted.biblebyheart.settings

import android.content.Context
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Toast
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.account.AccountResult
import com.calmted.biblebyheart.account.AccountSummary
import com.calmted.biblebyheart.ui.art.RowIcons
import com.calmted.biblebyheart.ui.kit.ActionColumn
import com.calmted.biblebyheart.ui.kit.BottomInset
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.kit.RowGroup
import com.calmted.biblebyheart.ui.kit.ScreenScroll
import com.calmted.biblebyheart.ui.kit.TopInset
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * The signed-in account: its name and email, the place where the sync state will show (hidden
 * until sync exists), then sign out and delete account. Sign-out and delete run through
 * [logOut] and [deleteAccount]; a finished change builds the app again through [relook].
 */
class UserScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    private val account: AccountSummary,
    private val logOut: (onResult: (AccountResult<Unit>) -> Unit) -> Unit,
    private val deleteAccount: (wipePhone: Boolean, onResult: (AccountResult<Unit>) -> Unit) -> Unit,
    private val relook: () -> Unit,
) : Screen() {
    private var parts: List<View> = emptyList()

    /** Where the delete question opens; set when the view is built. */
    private var root: FrameLayout? = null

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
        column.addView(Label(context, theme, TextStyle.TITLE).apply { text = account.userName }, spaced(0))
        column.addView(
            Label(context, theme, TextStyle.BODY, theme.palette.textSecond).apply { text = account.email },
            spaced(Metrics.SPACE_S),
        )
        // The place of the sync state: hidden until sync exists, so the layout does not change then.
        column.addView(LinearLayout(context).apply { visibility = View.GONE }, spaced(Metrics.SPACE_XL))
        val accent = theme.palette.accent
        val rows = listOf(
            RowGroup.row(context, theme, RowIcons.of(RowIcons.UPLOAD, accent), context.getString(R.string.settings_log_out)).apply {
                subtitle = context.getString(R.string.settings_log_out_line)
                setOnClickListener { logOutNow(context) }
            },
            RowGroup.row(context, theme, RowIcons.of(RowIcons.TRASH, accent), context.getString(R.string.settings_delete_account)).apply {
                subtitle = context.getString(R.string.settings_delete_account_line)
                setOnClickListener { confirmDelete() }
            },
        )
        RowGroup.addTo(column, theme, context.getString(R.string.settings_account), rows)
        parts = (0 until column.childCount).map(column::getChildAt)
        return root
    }

    override fun parts(): List<View> = parts

    private fun logOutNow(context: Context) {
        logOut { outcome -> finish(context, outcome) }
    }

    /** The question before the account is deleted, with the choice of the phone's data too. */
    private fun confirmDelete() {
        val host = root ?: return
        DeleteAccountDialog(host.context, theme(), clock) { wipePhone ->
            deleteAccount(wipePhone) { outcome -> finish(host.context, outcome) }
        }.showIn(host)
    }

    private fun finish(context: Context, outcome: AccountResult<Unit>) {
        if (outcome is AccountResult.Done) {
            relook()
        } else {
            Toast.makeText(context, R.string.settings_account_failed, Toast.LENGTH_LONG).show()
        }
    }

    private fun spaced(topDp: Int) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
    ).apply { topMargin = theme().dp(topDp) }
}
