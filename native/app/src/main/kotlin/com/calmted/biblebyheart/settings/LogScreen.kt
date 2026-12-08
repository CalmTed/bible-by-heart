package com.calmted.biblebyheart.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.data.LogEntry
import com.calmted.biblebyheart.data.LogKind
import com.calmted.biblebyheart.feedback.AppVersion
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.kit.ListRow
import com.calmted.biblebyheart.ui.kit.RowGroup
import com.calmted.biblebyheart.ui.kit.ScrollPosition
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme
import java.time.ZoneId

/**
 * The device log for the developer: its entries, newest first, each a line of time, kind, tag and
 * message, errors in the attention color. Two rows below the title share the log as text through
 * the share sheet and clear it.
 *
 * It shows what [loadEntries] hands over, on the main thread, and calls [clearEntries] when the
 * person clears it; the entries are shown again once it is cleared.
 */
class LogScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    private val loadEntries: (onLoaded: (Result<List<LogEntry>>) -> Unit) -> Unit,
    private val clearEntries: (onCleared: () -> Unit) -> Unit,
    restoredScrollY: Int = 0,
) : Screen() {
    private var parts: List<View> = emptyList()

    private val scrollPosition = ScrollPosition(restoredScrollY)

    /** Holds the entries group; it is built again on each load. */
    private var entriesBox: LinearLayout? = null

    /** The entries as last loaded; the share sheet sends them. */
    private var entries: List<LogEntry> = emptyList()

    override fun createView(context: Context): View {
        val theme = theme()
        val edge = theme.dp(Metrics.SCREEN_EDGE)
        val root = FrameLayout(context).apply { setBackgroundColor(theme.palette.background) }
        val scroll = ScrollView(context).apply {
            clipToPadding = false
            isVerticalScrollBarEnabled = false
        }
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(edge, theme.dp(TOP), edge, theme.dp(Metrics.SPACE_XXXL))
        }
        scrollPosition.attach(scroll)
        scroll.addView(column)
        root.addView(scroll, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        column.addView(Label(context, theme, TextStyle.TITLE).apply { setText(R.string.settings_log) })
        RowGroup.addTo(
            column, theme, context.getString(R.string.settings_log_actions),
            listOf(
                ListRow(context, theme).apply {
                    title = context.getString(R.string.settings_log_export)
                    setOnClickListener { share(context) }
                },
                ListRow(context, theme).apply {
                    title = context.getString(R.string.settings_log_clear)
                    setOnClickListener { clearEntries { reload() } }
                },
            ),
        )
        entriesBox = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }.also { column.addView(it) }
        parts = (0 until column.childCount).map(column::getChildAt)

        // The window reaches under the navigation bar from Android 15 on: the last rows scroll clear of it.
        scroll.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) = view.requestApplyInsets()
            override fun onViewDetachedFromWindow(view: View) {}
        })

        reload()
        return root
    }

    override fun parts(): List<View> = parts

    /** Loads the entries and shows them; entries that do not load keep the ones shown. */
    fun reload() {
        loadEntries { loaded ->
            loaded.fold(
                onSuccess = { entries = it; render(it) },
                onFailure = { Log.e(LOG_TAG, "Log not loaded", it) },
            )
        }
    }

    /** Builds the entries group of [shown], or a line saying the log is empty. */
    private fun render(shown: List<LogEntry>) {
        val box = entriesBox ?: return
        val context = box.context
        val theme = theme()
        box.removeAllViews()
        val rows = if (shown.isEmpty()) {
            listOf(Label(context, theme, TextStyle.BODY, theme.palette.textSecond).apply { setText(R.string.settings_log_empty) })
        } else {
            shown.map { entryLine(context, theme, it) }
        }
        RowGroup.addTo(box, theme, context.getString(R.string.settings_log_entries), rows)
        scrollPosition.restoreAfterRows()
    }

    /** Keeps the scroll position for the screen built again, such as after a change of language or theme. */
    override fun save(out: Bundle) = scrollPosition.save(out)

    /** One entry as a line of text; an error in the attention color. */
    private fun entryLine(context: Context, theme: Theme, entry: LogEntry): View {
        val color = if (entry.kind == LogKind.ERROR) theme.palette.attention else theme.palette.text
        return Label(context, theme, TextStyle.BODY, color).apply {
            text = LogText.line(entry, ZoneId.systemDefault())
            val inset = theme.dp(Metrics.SPACE_S)
            setPadding(inset, inset, inset, inset)
        }
    }

    /** Opens the share sheet with the log as text, its first line naming the app's version. */
    private fun share(context: Context) {
        val text = LogText.export(AppVersion.of(context), entries, ZoneId.systemDefault())
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.settings_log_share_subject))
            .putExtra(Intent.EXTRA_TEXT, text)
        try {
            context.startActivity(Intent.createChooser(send, null))
        } catch (e: ActivityNotFoundException) {
            Log.w(LOG_TAG, "No app to share the log", e)
        }
    }

    private companion object {
        /** Below the status bar, as on the other screens. */
        const val TOP = 48
        const val LOG_TAG = "LogScreen"
    }
}
