package com.calmted.biblebyheart.stats

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.feedback.ReportButton
import com.calmted.biblebyheart.ui.art.ChevronIcon
import com.calmted.biblebyheart.ui.kit.IconButton
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.kit.ScrollPosition
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle as NameStyle

/**
 * The days trained in one [month], as the old app showed them: the month's name between an arrow
 * back and one forward, then its days, each trained one shaded by how long it was trained. The
 * arrows and a sideways swipe go to the nearest month before or after with a day trained, and are
 * quiet when there is none. A tap on a trained day runs [openDay]; the bug runs [report]. [load]
 * hands over the times trained, on the main thread, each time the screen comes into sight.
 */
class CalendarScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    month: YearMonth,
    private val load: (onLoaded: (Result<TrainedTime>) -> Unit) -> Unit,
    val openDay: (LocalDate) -> Unit,
    val report: () -> Unit,
    restoredScrollY: Int = 0,
) : Screen() {
    private val scrollPosition = ScrollPosition(restoredScrollY)

    /** The month shown. */
    var month: YearMonth = month
        private set

    /** The times trained; null until they are first loaded. */
    var time: TrainedTime? = null
        private set

    /** Counts the loads asked for, so only the newest one's answer is shown. */
    private var loads = 0

    private var name: Label? = null
    private var back: IconButton? = null
    private var forward: IconButton? = null
    private var days: MonthDays? = null
    private var parts: List<View> = emptyList()

    override fun save(out: Bundle) {
        out.putString(MONTH, month.toString())
        scrollPosition.save(out)
    }

    /** Shows [month]. */
    fun turnTo(month: YearMonth) {
        this.month = month
        show()
    }

    /** Goes to the nearest month before (or, [forward], after) the one shown that has a day trained. */
    fun step(forward: Boolean) {
        val time = time ?: return
        month = (if (forward) time.monthAfter(month) else time.monthBefore(month)) ?: return
        show()
    }

    /** Shows the times trained, [time]. */
    fun show(time: TrainedTime) {
        this.time = time
        show()
    }

    private fun show() {
        val name = name ?: return
        val locale = name.resources.configuration.locales[0]
        val monthName = month.month.getDisplayName(NameStyle.FULL_STANDALONE, locale).replaceFirstChar { it.titlecase(locale) }
        val title = name.resources.getString(R.string.calendar_month, monthName, month.year)
        name.text = title
        val time = time ?: return
        days?.show(month, title, time)
        scrollPosition.restoreAfterRows()
        back?.let { quiet(it, time.monthBefore(month) == null) }
        forward?.let { quiet(it, time.monthAfter(month) == null) }
    }

    private fun quiet(button: View, quiet: Boolean) {
        button.isEnabled = !quiet
        button.alpha = if (quiet) Metrics.DISABLED_ALPHA else 1f
    }

    override fun createView(context: Context): View {
        val theme = theme()
        val p = theme.palette
        val edge = theme.dp(Metrics.SCREEN_EDGE)

        val body = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(edge, theme.dp(TOP), edge, theme.dp(Metrics.SPACE_XXXL))
        }
        val heading = Label(context, theme, TextStyle.TITLE).apply { setText(R.string.calendar_title) }
        val top = ReportButton.titleRow(context, theme, clock, heading, report)
        body.addView(top)

        val back = IconButton(context, theme, clock, ChevronIcon.of(p.text, forward = false), R.string.calendar_month_before) { step(false) }
        val forward = IconButton(context, theme, clock, ChevronIcon.of(p.text, forward = true), R.string.calendar_month_after) { step(true) }
        val name = Label(context, theme, TextStyle.HEADING).apply { gravity = Gravity.CENTER }
        val side = theme.dp(IconButton.SIZE)
        val monthRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(back, LinearLayout.LayoutParams(side, side))
            addView(name, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(forward, LinearLayout.LayoutParams(side, side))
        }
        body.addView(monthRow, spaced(theme, Metrics.SPACE_XL))
        val days = MonthDays(context, theme, open = { openDay(it) }, swipe = ::step)
        body.addView(days, spaced(theme, Metrics.SPACE_M))
        this.name = name
        this.back = back
        this.forward = forward
        this.days = days

        val scroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            addView(body)
        }
        scrollPosition.attach(scroll)
        val root = FrameLayout(context).apply {
            setBackgroundColor(p.background)
            addView(scroll, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        }
        // The window reaches under the navigation bar: the last days scroll up above it.
        val bottom = theme.dp(Metrics.SPACE_XXXL)
        root.setOnApplyWindowInsetsListener { _, insets ->
            val bar = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                insets.getInsets(WindowInsets.Type.navigationBars()).bottom
            } else {
                0
            }
            body.setPadding(edge, theme.dp(TOP), edge, bottom + bar)
            insets
        }
        root.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) {
                // The navigator adds the screen after the window handed out its insets: ask for them again.
                view.requestApplyInsets()
                reload()
            }

            override fun onViewDetachedFromWindow(view: View) {}
        })
        // Until the times are loaded both arrows are quiet: there is nowhere known to go.
        quiet(back, true)
        quiet(forward, true)
        parts = listOf(top, monthRow, days)
        show()
        return root
    }

    override fun parts(): List<View> = parts

    private fun reload() {
        val asked = ++loads
        load { loaded ->
            if (asked != loads) return@load
            // The calendar stays empty when the times cannot be read; nothing is lost by it.
            loaded.onSuccess(::show).onFailure { Log.w(LOG_TAG, "Calendar not loaded", it) }
        }
    }

    private fun spaced(theme: Theme, top: Int) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
    ).apply { topMargin = theme.dp(top) }

    companion object {
        private const val LOG_TAG = "Calendar"
        private const val MONTH = "month"

        /** Room above the title for the status bar, in dp. */
        private const val TOP = 48

        /** The month a saved calendar showed, this month when none was saved. */
        fun month(state: Bundle, now: YearMonth): YearMonth =
            state.getString(MONTH)?.let { runCatching { YearMonth.parse(it) }.getOrNull() } ?: now
    }
}
