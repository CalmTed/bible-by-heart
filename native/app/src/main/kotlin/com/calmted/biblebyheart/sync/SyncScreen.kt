package com.calmted.biblebyheart.sync

import android.content.Context
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.feedback.ReportButton
import com.calmted.biblebyheart.ui.kit.ActionColumn
import com.calmted.biblebyheart.ui.kit.Button
import com.calmted.biblebyheart.ui.kit.ConfirmDialog
import com.calmted.biblebyheart.ui.kit.Fold
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * Sync with the account, opened by its row in the settings: how it stands, when it last went to the
 * end, and when the last one stopped, why, what to do about it and what came back from the server.
 * "Sync now" syncs; "Turn off sync" asks once, then runs [turnOff]. It follows each step of [sync].
 * The bug runs [report].
 */
class SyncScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    private val sync: SyncDriver,
    private val turnOff: () -> Unit,
    val report: () -> Unit,
) : Screen() {
    private var parts: List<View> = emptyList()

    override fun createView(context: Context): View {
        val theme = theme()
        val p = theme.palette
        val root = FrameLayout(context)
        val column = ActionColumn(context, theme)
        root.addView(column, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        val title = Label(context, theme, TextStyle.TITLE).apply { setText(R.string.settings_sync) }
        column.addContent(ReportButton.titleRow(context, theme, clock, title, report))
        val state = Label(context, theme, TextStyle.BODY, p.textSecond)
        column.addContent(state, Metrics.SPACE_M)

        val pad = theme.dp(Metrics.SPACE_M)
        val advice = Label(context, theme, TextStyle.BODY)
        val detail = Label(context, theme, TextStyle.CAPTION, p.textSecond).apply { setTextIsSelectable(true) }
        val stopped = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            background = theme.rounded(p.surface, Metrics.CORNER)
            addView(Label(context, theme, TextStyle.BODY_STRONG, p.attention).apply { setText(R.string.sync_stopped_title) })
            listOf(advice, detail).forEach { line ->
                addView(line, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = theme.dp(Metrics.SPACE_S)
                })
            }
        }
        // The room over it folds with it.
        val stoppedFold = Fold(context, clock, stopped, theme.dp(Metrics.SPACE_L), open = false)
        column.addContent(stoppedFold)

        val now = Button(context, theme, clock).apply {
            setText(R.string.sync_now)
            setOnClickListener { sync.ask() }
        }
        column.addAction(now, ActionColumn.FIRST_ACTION_SPACE)
        val off = Button(context, theme, clock, Button.Kind.SECONDARY).apply {
            setText(R.string.sync_turn_off)
            setOnClickListener {
                ConfirmDialog(
                    context, theme, clock, R.string.sync_turn_off_title, R.string.sync_turn_off_text, R.string.sync_turn_off_confirm,
                    Button.Kind.PRIMARY, turnOff,
                ).showIn(root)
            }
        }
        column.addAction(off, Metrics.SPACE_M)

        sync.news.follow(root) {
            val shown = sync.state
            val problem = shown.advice.takeIf { !shown.running }
            // With a reason below, the line over it only says when sync last worked.
            state.text = if (problem == null) SyncText.line(context, shown) else SyncText.last(context, shown)
            // What folds away keeps its words on the way.
            if (problem != null) {
                advice.setText(SyncText.advice(problem))
                detail.text = shown.detail?.let { SyncText.detail(context, it) }
            }
            stoppedFold.show(problem != null)
            now.isEnabled = shown.agreed && !shown.running
        }
        parts = column.parts()
        return root
    }

    override fun parts(): List<View> = parts
}
