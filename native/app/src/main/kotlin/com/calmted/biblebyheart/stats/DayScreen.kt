package com.calmted.biblebyheart.stats

import android.content.Context
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.text.format.DateFormat
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.data.DataNews
import com.calmted.biblebyheart.feedback.ReportButton
import com.calmted.biblebyheart.ui.kit.BottomInset
import com.calmted.biblebyheart.ui.kit.Button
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
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Date

/**
 * One [day]: the week strip with the day ringed, the date and the days in a row that end on it, the
 * day's card (its score, time spent and verses, its records and a level risen), then its tests by
 * session, each session under its part of the day and its start and finish time. A test card names
 * its passage, its level and its time, the level it rose to when it did (outlined in the accent),
 * and when it slipped, an outline in the attention red, "Worth repeating soon" and the words that
 * slipped. One button at the bottom repeats the passages that slipped. No error counts.
 *
 * Everything under the title follows a sideways drag: past halfway, or flicked, it slides out and the
 * nearest day trained before or after slides in on a spring, and [onDay] hears of it; with no day
 * that way it resists and bounces back. A tap on the strip turns to that day the same way. The strip
 * itself stands while the day changes within its week, only its ring moves; it slides along to a day
 * of another week. The button runs [repeat] with the
 * passages' ids. The bug runs [report]. [load] hands over the day's summary, on the main thread,
 * each time the screen comes into sight or its day changes.
 */
class DayScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    day: LocalDate,
    private val load: (day: LocalDate, onLoaded: (Result<DaySummary>) -> Unit) -> Unit,
    private val onDay: (LocalDate) -> Unit,
    private val repeat: (passageIds: List<String>) -> Unit,
    val report: () -> Unit,
    restoredScrollY: Int = 0,
) : Screen() {
    private val scrollPosition = ScrollPosition(restoredScrollY)

    /** The day shown. */
    var day: LocalDate = day
        private set

    /** The day's summary; null until it is loaded. */
    var summary: DaySummary? = null
        private set

    /** Counts the loads asked for, so only the newest one's answer is shown. */
    private var loads = 0

    private var builtTheme: Theme? = null
    private var date: Label? = null
    private var strip: WeekStrip? = null
    private var inARow: Label? = null
    private var overview: LinearLayout? = null
    private var sessions: LinearLayout? = null
    private var note: Label? = null
    private var repeatButton: Button? = null
    private var parts: List<View> = emptyList()

    /** The parts that move with every turn: everything under the strip. */
    private var moving: List<View> = emptyList()

    /** Whether the strip slides with the turn under way, known once its day is; null while a finger may still choose. */
    private var stripSlides: Boolean? = null
    private var turn: SideTurn? = null

    override fun save(out: Bundle) {
        out.putString(DAY, day.toString())
        scrollPosition.save(out)
    }

    /** Goes to the nearest day trained before (or, [forward], after) the one shown. */
    fun step(forward: Boolean) {
        val summary = summary?.takeIf { it.day == day } ?: return
        turnTo((if (forward) summary.dayAfter else summary.dayBefore) ?: return)
    }

    /** Whether there is a day trained before (or, [forward], after) the one shown. */
    private fun canStep(forward: Boolean): Boolean {
        val summary = summary?.takeIf { it.day == day } ?: return false
        return (if (forward) summary.dayAfter else summary.dayBefore) != null
    }

    /** Turns to [to], a day tapped on the strip, sliding as a swipe does. */
    private fun tap(to: LocalDate) {
        if (to == day) return
        val turn = turn
        if (turn == null) {
            turnTo(to)
            return
        }
        stripSlides = false
        turn.go(forward = to > day) { turnTo(to) }
    }

    private fun sameWeek(a: LocalDate, b: LocalDate): Boolean = WeekStrip.mondayOf(a) == WeekStrip.mondayOf(b)

    /** Puts the parts [offset] pixels from their places, the strip only when the day turned to is of another week. */
    private fun place(offset: Float) {
        moving.forEach { it.translationX = offset }
        val summary = summary?.takeIf { it.day == day }
        val neighbour = if (offset < 0f) summary?.dayAfter else summary?.dayBefore
        val slides = stripSlides ?: (neighbour != null && !sameWeek(day, neighbour))
        strip?.translationX = if (slides) offset else 0f
        if (offset == 0f) stripSlides = null
    }

    /** Shows [to], any day, and loads it; another week's strip follows once it is loaded. */
    private fun turnTo(to: LocalDate) {
        if (to == day) return
        stripSlides = !sameWeek(day, to)
        day = to
        onDay(day)
        showDate()
        strip?.ringTo(day)
        // What the day before showed goes at once, so it never stands under the new date.
        overview?.removeAllViews()
        sessions?.removeAllViews()
        note?.visibility = View.GONE
        repeatButton?.visibility = View.GONE
        reload()
    }

    /** Shows [summary], the day's numbers and its tests by session. */
    fun show(summary: DaySummary) {
        if (summary.day != day) return
        this.summary = summary
        scrollPosition.restoreAfterRows()
        val theme = builtTheme ?: return
        val overview = overview ?: return
        val sessions = sessions ?: return
        strip?.show(summary.day, summary.trainedWeek)
        inARow?.let { line ->
            line.visibility = if (summary.inARow > 0) View.VISIBLE else View.GONE
            line.text = DaysInARow.text(line.resources, summary.inARow)
        }
        overview.removeAllViews()
        sessions.removeAllViews()
        showRepeat(summary.toRepeat)
        if (summary.sessions.isEmpty()) {
            note?.setText(R.string.calendar_day_nothing)
            note?.visibility = View.VISIBLE
            return
        }
        note?.visibility = View.GONE
        DayOverview.lay(overview, theme, summary)
        val timeFormat = DateFormat.getTimeFormat(sessions.context)
        summary.sessions.forEach { session ->
            sessions.addView(Label(sessions.context, theme, TextStyle.CAPTION, theme.palette.textSecond).apply {
                text = resources.getString(
                    R.string.calendar_session,
                    resources.getString(partName(session.part)),
                    timeFormat.format(Date(session.startedAt)),
                    timeFormat.format(Date(session.finishedAt)),
                )
            }, spaced(theme, Metrics.SPACE_XL))
            session.tests.chunked(2).forEach { pair ->
                val row = LinearLayout(sessions.context).apply { orientation = LinearLayout.HORIZONTAL }
                pair.forEachIndexed { i, test ->
                    row.addView(card(sessions.context, theme, test), LinearLayout.LayoutParams(
                        0, LinearLayout.LayoutParams.MATCH_PARENT, 1f,
                    ).apply { if (i == 1) marginStart = theme.dp(Metrics.SPACE_S) })
                }
                // A single card keeps half the row, as when it has a neighbor. The empty half fills
                // the row's height too: a row sizes itself only by children that do not fill it,
                // unless all of them do.
                if (pair.size == 1) {
                    row.addView(View(sessions.context), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                        marginStart = theme.dp(Metrics.SPACE_S)
                    })
                }
                sessions.addView(row, spaced(theme, Metrics.SPACE_S))
            }
        }
    }

    /** A test's card: its passage, its level, the level it rose to, its time, and the words that slipped in it. */
    private fun card(context: Context, theme: Theme, test: DayTest): View {
        val p = theme.palette
        val pad = theme.dp(Metrics.SPACE_M)
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            background = outline(theme, test)
            addView(Label(context, theme, TextStyle.BODY_STRONG).apply { text = test.address })
            addView(Label(context, theme, TextStyle.CAPTION, p.textSecond).apply {
                val newLevel = test.newLevel
                val level = if (newLevel == null) {
                    resources.getString(R.string.stats_level, test.level)
                } else {
                    resources.getString(R.string.calendar_level_up, test.level, newLevel)
                }
                text = resources.getString(
                    R.string.calendar_test_detail,
                    level,
                    resources.duration(test.timeMs),
                )
            })
            if (test.slipped) {
                addView(Label(context, theme, TextStyle.CAPTION_STRONG, p.attention).apply {
                    setText(R.string.finish_worth_repeating)
                })
            }
            if (test.slippedWords.isNotEmpty()) {
                addView(Label(context, theme, TextStyle.CAPTION, p.attention).apply {
                    text = resources.getString(R.string.finish_slipped_words, test.slippedWords.joinToString(", "))
                })
            }
        }
    }

    /** A slip outlines the card in the attention red, a level reached in the accent gradient; a plain test has no outline. */
    private fun outline(theme: Theme, test: DayTest): Drawable = when {
        test.slipped -> theme.rounded(theme.palette.surface, Metrics.CORNER).apply {
            setStroke(theme.dp(Metrics.OUTLINE), theme.palette.attention)
        }
        test.newLevel != null -> theme.gradientOutline(Metrics.CORNER)
        else -> theme.rounded(theme.palette.surface, Metrics.CORNER)
    }

    /** The repeat button at the bottom: hidden when no passage slipped, else naming the passages it repeats. */
    private fun showRepeat(toRepeat: List<DayRepeat>) {
        val button = repeatButton ?: return
        val resources = button.resources
        button.visibility = if (toRepeat.isEmpty()) View.GONE else View.VISIBLE
        button.text = if (toRepeat.size == 1) {
            resources.getString(R.string.finish_repeat_one, toRepeat[0].address)
        } else {
            resources.getQuantityString(R.plurals.finish_repeat_these, toRepeat.size, toRepeat.size)
        }
    }

    private fun showDate() {
        val date = date ?: return
        val locale = date.resources.configuration.locales[0]
        date.text = day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale))
    }

    override fun createView(context: Context): View {
        val theme = theme()
        builtTheme = theme
        val p = theme.palette
        val edge = theme.dp(Metrics.SCREEN_EDGE)

        val body = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(edge, theme.dp(TopInset.GAP), edge, theme.dp(BottomInset.GAP))
            // A turning day slides across the side gutters, not only inside them.
            clipToPadding = false
        }
        val heading = Label(context, theme, TextStyle.TITLE).apply { setText(R.string.calendar_day_title) }
        val top = ReportButton.titleRow(context, theme, clock, heading, report)
        body.addView(top)

        val strip = WeekStrip(context, this.theme, clock) { tap(it) }
        body.addView(strip, spaced(theme, Metrics.SPACE_XL))
        val date = Label(context, theme, TextStyle.HEADING).apply { gravity = Gravity.CENTER }
        body.addView(date, spaced(theme, Metrics.SPACE_L))
        val inARow = Label(context, theme, TextStyle.BODY, p.textSecond).apply {
            gravity = Gravity.CENTER
            visibility = View.GONE
        }
        body.addView(inARow, spaced(theme, Metrics.SPACE_XS))
        val note = Label(context, theme, TextStyle.BODY, p.textSecond).apply {
            gravity = Gravity.CENTER
            visibility = View.GONE
        }
        body.addView(note, spaced(theme, Metrics.SPACE_XXXL))
        val overview = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        body.addView(overview, spaced(theme, Metrics.SPACE_M))
        val sessions = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        body.addView(sessions, spaced(theme, 0))
        val repeatButton = Button(context, theme, clock, Button.Kind.SECONDARY).apply {
            visibility = View.GONE
            setOnClickListener { summary?.let { shown -> repeat(shown.toRepeat.map { it.passageId }) } }
        }
        body.addView(repeatButton, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, theme.dp(Metrics.BUTTON_HEIGHT),
        ).apply { topMargin = theme.dp(Metrics.SPACE_L) })
        this.date = date
        this.strip = strip
        this.inARow = inARow
        this.note = note
        this.overview = overview
        this.sessions = sessions
        this.repeatButton = repeatButton

        val scroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            addView(body)
        }
        scrollPosition.attach(scroll)
        val root = TurnFrame(context).apply {
            setBackgroundColor(p.background)
            addView(scroll, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        }
        moving = listOf(date, inARow, note, overview, sessions, repeatButton)
        val turn = SideTurn(
            clock,
            ViewConfiguration.get(context).scaledTouchSlop.toFloat(),
            width = { root.width.toFloat() },
            besideShown = false,
            can = ::canStep,
            place = ::place,
            turn = ::step,
        )
        root.turn = turn
        this.turn = turn
        BottomInset.scrollClear(scroll)
        DataNews.follow(root, ::reload)
        parts = listOf(top, strip, date, inARow, overview, sessions, repeatButton)
        showDate()
        summary?.let(::show)
        return root
    }

    override fun parts(): List<View> = parts

    private fun reload() {
        val asked = ++loads
        val day = day
        load(day) { loaded ->
            if (asked != loads) return@load
            loaded.onSuccess(::show).onFailure {
                Log.w(LOG_TAG, "Day not loaded", it)
                // A day shown before stays; with none yet, a calm line says it could not be read.
                if (summary?.day != day) {
                    overview?.removeAllViews()
                    sessions?.removeAllViews()
                    note?.setText(R.string.calendar_day_not_loaded)
                    note?.visibility = View.VISIBLE
                }
            }
        }
    }

    private fun spaced(theme: Theme, top: Int) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
    ).apply { topMargin = theme.dp(top) }

    companion object {
        private const val LOG_TAG = "CalendarDay"
        private const val DAY = "day"

        private fun partName(part: DayPart): Int = when (part) {
            DayPart.MORNING -> R.string.calendar_part_morning
            DayPart.AFTERNOON -> R.string.calendar_part_afternoon
            DayPart.EVENING -> R.string.calendar_part_evening
            DayPart.NIGHT -> R.string.calendar_part_night
        }

        /** The day a saved day screen showed, [today] when none was saved. */
        fun day(state: Bundle, today: LocalDate): LocalDate =
            state.getString(DAY)?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: today
    }
}
