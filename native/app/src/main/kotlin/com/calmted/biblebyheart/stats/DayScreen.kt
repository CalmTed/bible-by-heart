package com.calmted.biblebyheart.stats

import android.content.Context
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import android.text.format.DateFormat
import android.util.Log
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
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
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Date
import kotlin.math.abs

/**
 * One trained [day], as the old app showed it: the date between an arrow back and one forward,
 * the score at the day's end, the time spent, the sessions and the verses tested, then its tests
 * by session, each session under its start and finish time. A test card names its passage and the
 * level it was taken at, the level it rose to when it did (outlined in the accent), and when it
 * slipped, an outline in the attention red and the words that slipped. No error counts.
 *
 * The arrows and a sideways swipe go to the nearest day trained before or after, and tell
 * [onDay]; they are quiet when there is none. The bug runs [report]. [load] hands over the day's
 * summary, on the main thread, each time the screen comes into sight or its day changes.
 */
class DayScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    day: LocalDate,
    private val load: (day: LocalDate, onLoaded: (Result<DaySummary>) -> Unit) -> Unit,
    private val onDay: (LocalDate) -> Unit,
    val report: () -> Unit,
) : Screen() {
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
    private var back: IconButton? = null
    private var forward: IconButton? = null
    private var tiles: LinearLayout? = null
    private var sessions: LinearLayout? = null
    private var note: Label? = null
    private var parts: List<View> = emptyList()

    override fun save(out: Bundle) {
        out.putString(DAY, day.toString())
    }

    /** Goes to the nearest day trained before (or, [forward], after) the one shown. */
    fun step(forward: Boolean) {
        val summary = summary?.takeIf { it.day == day } ?: return
        day = (if (forward) summary.dayAfter else summary.dayBefore) ?: return
        onDay(day)
        showDate()
        // Until the new day is loaded both arrows are quiet: its neighbors are not known yet.
        back?.let { quiet(it, true) }
        this.forward?.let { quiet(it, true) }
        reload()
    }

    /** Shows [summary], the day's numbers and its tests by session. */
    fun show(summary: DaySummary) {
        if (summary.day != day) return
        this.summary = summary
        val theme = builtTheme ?: return
        val tiles = tiles ?: return
        val sessions = sessions ?: return
        back?.let { quiet(it, summary.dayBefore == null) }
        forward?.let { quiet(it, summary.dayAfter == null) }
        tiles.removeAllViews()
        sessions.removeAllViews()
        if (summary.sessions.isEmpty()) {
            note?.setText(R.string.calendar_day_nothing)
            note?.visibility = View.VISIBLE
            return
        }
        note?.visibility = View.GONE
        StatTiles.lay(tiles, theme, listOf(
            StatTiles.Tile(summary.score.toString(), R.string.stats_score),
            StatTiles.Tile(clockTime(summary.timeMs), R.string.stats_time_spent),
            StatTiles.Tile(summary.sessions.size.toString(), R.string.stats_sessions),
            StatTiles.Tile(summary.verses.toString(), R.string.stats_verses),
        ))
        val timeFormat = DateFormat.getTimeFormat(sessions.context)
        summary.sessions.forEach { session ->
            sessions.addView(Label(sessions.context, theme, TextStyle.CAPTION, theme.palette.textSecond).apply {
                text = resources.getString(
                    R.string.calendar_session,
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

    /** A test's card: its passage, its level and the level it rose to, and the words that slipped in it. */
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
                text = if (newLevel == null) {
                    resources.getString(R.string.stats_level, test.level)
                } else {
                    resources.getString(R.string.calendar_level_up, test.level, newLevel)
                }
            })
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

    private fun showDate() {
        val date = date ?: return
        val locale = date.resources.configuration.locales[0]
        date.text = day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale))
    }

    private fun quiet(button: View, quiet: Boolean) {
        button.isEnabled = !quiet
        button.alpha = if (quiet) Metrics.DISABLED_ALPHA else 1f
    }

    override fun createView(context: Context): View {
        val theme = theme()
        builtTheme = theme
        val p = theme.palette
        val edge = theme.dp(Metrics.SCREEN_EDGE)

        val body = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(edge, theme.dp(TOP), edge, theme.dp(Metrics.SPACE_XXXL))
        }
        val heading = Label(context, theme, TextStyle.TITLE).apply { setText(R.string.calendar_day_title) }
        val top = ReportButton.titleRow(context, theme, clock, heading, report)
        body.addView(top)

        val back = IconButton(context, theme, clock, ChevronIcon.of(p.text, forward = false), R.string.calendar_day_before) { step(false) }
        val forward = IconButton(context, theme, clock, ChevronIcon.of(p.text, forward = true), R.string.calendar_day_after) { step(true) }
        val date = Label(context, theme, TextStyle.HEADING).apply { gravity = Gravity.CENTER }
        val side = theme.dp(IconButton.SIZE)
        val dayRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(back, LinearLayout.LayoutParams(side, side))
            addView(date, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(forward, LinearLayout.LayoutParams(side, side))
        }
        body.addView(dayRow, spaced(theme, Metrics.SPACE_XL))
        val note = Label(context, theme, TextStyle.BODY, p.textSecond).apply {
            gravity = Gravity.CENTER
            visibility = View.GONE
        }
        body.addView(note, spaced(theme, Metrics.SPACE_XXXL))
        val tiles = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        body.addView(tiles, spaced(theme, Metrics.SPACE_M))
        val sessions = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        body.addView(sessions, spaced(theme, 0))
        this.date = date
        this.back = back
        this.forward = forward
        this.note = note
        this.tiles = tiles
        this.sessions = sessions

        val scroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            addView(body)
        }
        val swipes = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                val start = e1 ?: return false
                val dx = e2.x - start.x
                if (abs(velocityX) <= abs(velocityY) || abs(dx) < theme.dp(SWIPE_LEAST)) return false
                step(dx < 0)
                return true
            }
        })
        val root = object : FrameLayout(context) {
            // Watches every touch on its way down, so a sideways swipe anywhere turns the day while
            // the scroll and the buttons still get their touches.
            override fun dispatchTouchEvent(event: MotionEvent): Boolean {
                swipes.onTouchEvent(event)
                return super.dispatchTouchEvent(event)
            }
        }.apply {
            setBackgroundColor(p.background)
            addView(scroll, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        }
        // The window reaches under the navigation bar: the last tests scroll up above it.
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
        // Until the day is loaded both arrows are quiet: there is nowhere known to go.
        quiet(back, true)
        quiet(forward, true)
        parts = listOf(top, dayRow, tiles, sessions)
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
                    tiles?.removeAllViews()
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

        /** Room above the title for the status bar, in dp. */
        private const val TOP = 48

        /** The least sideways distance that counts as a swipe, in dp. */
        private const val SWIPE_LEAST = 48

        /** The day a saved day screen showed, [today] when none was saved. */
        fun day(state: Bundle, today: LocalDate): LocalDate =
            state.getString(DAY)?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: today
    }
}
