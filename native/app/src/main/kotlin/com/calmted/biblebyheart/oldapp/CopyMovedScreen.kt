package com.calmted.biblebyheart.oldapp

import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.ui.PlaceholderScreen.Action
import com.calmted.biblebyheart.ui.kit.Button
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme
import java.text.DateFormat
import java.time.Instant
import java.util.Date

/**
 * Shown once, on the start that moved only the old app's daily copy because its newer data could
 * not be read: a short calm note naming when the copy is from, that the day streak is kept, and
 * a way to send a report through the share sheet. [copiedAt] is when the copy was last changed,
 * null if it never was; [reason] says why the newer data could not be read.
 */
class CopyMovedScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    val copiedAt: Long?,
    val reason: String,
    next: () -> Unit,
) : Screen() {
    val actions: List<Action> = listOf(
        Action(R.string.copy_moved_continue, next),
        Action(R.string.copy_moved_report) { view?.let { report(it.context) } },
    )

    private var view: View? = null
    private var parts: List<View> = emptyList()

    override fun createView(context: Context): View {
        val theme = theme()
        val p = theme.palette
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            val edge = theme.dp(Metrics.SCREEN_EDGE)
            setPadding(edge, theme.dp(TOP), edge, theme.dp(Metrics.SPACE_XXXL))
        }
        column.addView(Label(context, theme, TextStyle.TITLE).apply { setText(R.string.copy_moved_title) })
        column.addView(
            Label(context, theme, TextStyle.BODY, p.textSecond).apply { text = body(context) },
            spaced(theme, Metrics.SPACE_S),
        )
        actions.forEachIndexed { i, action ->
            val kind = if (i == 0) Button.Kind.PRIMARY else Button.Kind.SECONDARY
            Button(context, theme, clock, kind).apply {
                setText(action.label)
                setOnClickListener { action.run() }
            }.also { column.addView(it, spaced(theme, if (i == 0) Metrics.SPACE_XXL else Metrics.SPACE_M)) }
        }
        parts = (0 until column.childCount).map(column::getChildAt)
        val root = ScrollView(context).apply {
            setBackgroundColor(p.background)
            isFillViewport = true
            addView(column)
        }
        view = root
        return root
    }

    private fun body(context: Context): String {
        val at = copiedAt ?: return context.getString(R.string.copy_moved_body_undated)
        val locale = context.resources.configuration.locales[0]
        val date = DateFormat.getDateTimeInstance(DateFormat.LONG, DateFormat.SHORT, locale).format(Date(at))
        return context.getString(R.string.copy_moved_body, date)
    }

    override fun parts(): List<View> = parts

    override fun save(out: Bundle) {
        if (copiedAt != null) out.putLong(COPIED_AT, copiedAt)
        out.putString(REASON, reason)
    }

    /** The report names the copy's time in UTC, so it reads the same wherever it is read. */
    private fun report(context: Context) = ReportSheet.open(
        context,
        subject = context.getString(R.string.copy_moved_report_subject),
        intro = context.getString(R.string.copy_moved_report_intro),
        reason = listOfNotNull(reason.ifEmpty { null }, copiedAt?.let { "copy: ${Instant.ofEpochMilli(it)}" })
            .joinToString("\n"),
    )

    private fun spaced(theme: Theme, topDp: Int) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
    ).apply { topMargin = theme.dp(topDp) }

    companion object {
        private const val COPIED_AT = "copied_at"
        private const val REASON = "reason"

        /** Below the status bar, as on the other screens. */
        private const val TOP = 48

        /** The copy's time [save] wrote, or null. */
        fun copiedAt(state: Bundle): Long? = if (state.containsKey(COPIED_AT)) state.getLong(COPIED_AT) else null

        /** The reason [save] wrote. */
        fun reason(state: Bundle): String = state.getString(REASON).orEmpty()
    }
}
