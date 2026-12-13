package com.calmted.biblebyheart.stats

import android.content.Context
import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.feedback.ReportButton
import com.calmted.biblebyheart.ui.art.ChevronIcon
import com.calmted.biblebyheart.ui.kit.BottomInset
import com.calmted.biblebyheart.ui.kit.IconButton
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.kit.ScrollPosition
import com.calmted.biblebyheart.ui.kit.TopInset
import com.calmted.biblebyheart.ui.kit.TurnFrame
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.motion.SideTurn
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle as NameStyle

/**
 * The days trained in one [month], as the old app showed them: the month's name between an arrow
 * back and one forward, then its days, each trained one shaded by how long it was trained, and under
 * them what was trained in the month. The
 * arrows and a sideways swipe go to the nearest month before or after with a day trained, and are
 * quiet when there is none. Under a sideways drag the month and its name follow the finger and the
 * next month slides in beside them, settling on a spring; with no month that way they resist and
 * bounce back. The arrows turn the same way. A tap on a trained day runs [openDay]; the bug runs [report]. [load]
 * hands over the days trained, on the main thread, each time the screen comes into sight.
 */
class CalendarScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    month: YearMonth,
    private val load: (onLoaded: (Result<CalendarDays>) -> Unit) -> Unit,
    val openDay: (LocalDate) -> Unit,
    val report: () -> Unit,
    restoredScrollY: Int = 0,
) : Screen() {
    private val scrollPosition = ScrollPosition(restoredScrollY)

    /** The month shown. */
    var month: YearMonth = month
        private set

    /** The days trained; null until they are first loaded. */
    var calendar: CalendarDays? = null
        private set

    /** Counts the loads asked for, so only the newest one's answer is shown. */
    private var loads = 0

    private var name: Label? = null
    private var back: IconButton? = null
    private var forward: IconButton? = null
    private var days: MonthPage? = null

    /** The month beside the one shown, sliding in under a drag, and its name. */
    private var besideDays: MonthPage? = null
    private var besideName: Label? = null

    /** The month [besideDays] shows; null until one is shown. */
    private var besideMonth: YearMonth? = null
    private var turn: SideTurn? = null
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
        month = neighbour(forward) ?: return
        show()
    }

    /** The nearest month before (or, [forward], after) the one shown that has a day trained. */
    private fun neighbour(forward: Boolean): YearMonth? {
        val time = calendar?.time ?: return null
        return if (forward) time.monthAfter(month) else time.monthBefore(month)
    }

    private fun title(name: Label, month: YearMonth): String {
        val locale = name.resources.configuration.locales[0]
        val monthName = month.month.getDisplayName(NameStyle.FULL_STANDALONE, locale).replaceFirstChar { it.titlecase(locale) }
        return name.resources.getString(R.string.calendar_month, monthName, month.year)
    }

    /**
     * Places the month shown [offset] pixels from its place, its name as far across the name's own
     * room, and the month the drag goes toward beside them.
     */
    private fun place(offset: Float, width: Float, nameWidth: Float) {
        val days = days ?: return
        val name = name ?: return
        val besideDays = besideDays ?: return
        val besideName = besideName ?: return
        val nameOffset = if (width > 0f) offset * nameWidth / width else 0f
        days.translationX = offset
        name.translationX = nameOffset
        val calendar = calendar
        val beside = if (offset == 0f) null else neighbour(forward = offset < 0f)
        if (beside == null || calendar == null) {
            besideDays.visibility = View.INVISIBLE
            besideName.visibility = View.INVISIBLE
            return
        }
        val side = if (offset < 0f) 1f else -1f
        if (beside != besideMonth) {
            besideMonth = beside
            val title = title(besideName, beside)
            besideDays.show(beside, title, calendar)
            besideName.text = title
        }
        besideDays.translationX = offset + side * width
        besideName.translationX = nameOffset + side * nameWidth
        besideDays.visibility = View.VISIBLE
        besideName.visibility = View.VISIBLE
    }

    /** Shows the days trained, [calendar]. */
    fun show(calendar: CalendarDays) {
        this.calendar = calendar
        besideMonth = null
        show()
    }

    private fun show() {
        val name = name ?: return
        val title = title(name, month)
        name.text = title
        val calendar = calendar ?: return
        val time = calendar.time
        days?.show(month, title, calendar)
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
            setPadding(edge, theme.dp(TopInset.GAP), edge, theme.dp(BottomInset.GAP))
        }
        val heading = Label(context, theme, TextStyle.TITLE).apply { setText(R.string.calendar_title) }
        val top = ReportButton.titleRow(context, theme, clock, heading, report)
        body.addView(top)

        val back = IconButton(context, theme, clock, ChevronIcon.of(p.text, forward = false), R.string.calendar_month_before) { go(false) }
        val forward = IconButton(context, theme, clock, ChevronIcon.of(p.text, forward = true), R.string.calendar_month_after) { go(true) }
        val name = Label(context, theme, TextStyle.HEADING).apply { gravity = Gravity.CENTER }
        val besideName = Label(context, theme, TextStyle.HEADING).apply {
            gravity = Gravity.CENTER
            visibility = View.INVISIBLE
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val names = FrameLayout(context).apply {
            addView(name, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT))
            addView(besideName, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT))
        }
        val side = theme.dp(IconButton.SIZE)
        val monthRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(back, LinearLayout.LayoutParams(side, side))
            addView(names, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(forward, LinearLayout.LayoutParams(side, side))
        }
        body.addView(monthRow, spaced(theme, Metrics.SPACE_XL))
        val days = MonthPage(context, theme, open = { openDay(it) })
        val besideDays = MonthPage(context, theme, open = {}).apply {
            visibility = View.INVISIBLE
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        // The two months lie on one another; the one beside is moved a screen's width aside.
        val stage = FrameLayout(context).apply {
            clipChildren = false
            addView(days, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT))
            addView(besideDays, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT))
        }
        body.addView(stage, spaced(theme, Metrics.SPACE_M))
        // The months slide in across the side gutters, not only inside them.
        body.clipChildren = false
        body.clipToPadding = false
        this.name = name
        this.besideName = besideName
        this.besideDays = besideDays
        this.back = back
        this.forward = forward
        this.days = days

        val scroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            addView(body)
        }
        scrollPosition.attach(scroll)
        val root = TurnFrame(context).apply {
            setBackgroundColor(p.background)
            addView(scroll, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        }
        val turn = SideTurn(
            clock,
            ViewConfiguration.get(context).scaledTouchSlop.toFloat(),
            width = { root.width.toFloat() },
            besideShown = true,
            can = { forward -> neighbour(forward) != null },
            place = { offset -> place(offset, root.width.toFloat(), names.width.toFloat()) },
            turn = ::step,
        )
        root.turn = turn
        this.turn = turn
        BottomInset.scrollClear(scroll)
        root.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) = reload()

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

    /** Turns to the month before or after with a day trained, sliding as a drag does. */
    private fun go(forward: Boolean) {
        turn?.go(forward) ?: step(forward)
    }

    private fun reload() {
        val asked = ++loads
        load { loaded ->
            if (asked != loads) return@load
            // The calendar stays empty when the days cannot be read; nothing is lost by it.
            loaded.onSuccess(::show).onFailure { Log.w(LOG_TAG, "Calendar not loaded", it) }
        }
    }

    private fun spaced(theme: Theme, top: Int) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
    ).apply { topMargin = theme.dp(top) }

    companion object {
        private const val LOG_TAG = "Calendar"
        private const val MONTH = "month"

        /** The month a saved calendar showed, this month when none was saved. */
        fun month(state: Bundle, now: YearMonth): YearMonth =
            state.getString(MONTH)?.let { runCatching { YearMonth.parse(it) }.getOrNull() } ?: now
    }
}
