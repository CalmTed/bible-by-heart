package com.calmted.biblebyheart.stats

import android.content.Context
import android.graphics.Color
import android.os.Build
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.feedback.ReportButton
import com.calmted.biblebyheart.ui.art.ClockIcon
import com.calmted.biblebyheart.ui.kit.IconButton
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.kit.NoteDialog
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * The totals of all training, as the old app showed them: the score large in the middle with how
 * much it grew this month beside it, and a "?" that explains how it is counted; under it two
 * columns of numbers (passages, verses, the average time per day and per week trained with how
 * this month moved them, the average test and session, the time spent, the sessions); then, for
 * each level trained at, its passages and verses now and the time its tests took. No error counts.
 *
 * The clock runs [calendar], the bug [report]. [load] hands over the summary, on the main thread,
 * each time the screen comes into sight.
 */
class StatsScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    private val load: (onLoaded: (Result<StatsSummary>) -> Unit) -> Unit,
    val calendar: () -> Unit,
    val report: () -> Unit,
) : Screen() {
    /** What the screen shows; null until it is first loaded. */
    var summary: StatsSummary? = null
        private set

    /** Counts the loads asked for, so only the newest one's answer is shown. */
    private var loads = 0

    private var builtTheme: Theme? = null
    private var score: Label? = null
    private var scoreChange: Label? = null
    private var scoreRow: View? = null
    private var grid: LinearLayout? = null
    private var levels: LinearLayout? = null
    private var notLoaded: Label? = null
    private var parts: List<View> = emptyList()

    /** The explanation of the score, while it is open or closing. */
    private var explanation: NoteDialog? = null

    /** Back closes the explanation of the score first. */
    override val canStepBack: Boolean
        get() = explanation?.let { it.isAttachedToWindow && !it.isClosing } == true

    override fun stepBack() {
        explanation?.close()
    }

    /** Shows [summary]: the score, the numbers of all training and those of each level trained at. */
    fun show(summary: StatsSummary) {
        this.summary = summary
        val theme = builtTheme ?: return
        val grid = grid ?: return
        val levels = levels ?: return
        val p = theme.palette
        val totals = summary.totals
        score?.text = totals.score.toString()
        scoreChange?.let {
            it.text = signed(totals.scoreChange)
            it.setTextColor(StatTiles.changeColor(theme, totals.scoreChange))
        }
        scoreRow?.visibility = View.VISIBLE
        notLoaded?.visibility = View.GONE
        val resources = grid.resources
        val percent = { change: Int -> resources.getString(R.string.stats_percent, signed(change)) }
        grid.removeAllViews()
        StatTiles.lay(grid, theme, listOf(
            StatTiles.Tile(summary.all.passages.toString(), R.string.stats_passages),
            StatTiles.Tile(summary.all.verses.toString(), R.string.stats_verses),
            StatTiles.Tile(clockTime(totals.dayAverage.ms), R.string.stats_day_time, totals.dayAverage.changePercent, percent),
            StatTiles.Tile(clockTime(totals.weekAverage.ms), R.string.stats_week_time, totals.weekAverage.changePercent, percent),
            StatTiles.Tile(clockTime(totals.averageTestMs), R.string.stats_test_time),
            StatTiles.Tile(clockTime(totals.averageSessionMs), R.string.stats_session_time),
            StatTiles.Tile(clockTime(totals.timeMs), R.string.stats_time_spent),
            StatTiles.Tile(totals.sessions.toString(), R.string.stats_sessions),
        ))
        levels.removeAllViews()
        summary.atLevel.forEach { (level, count) ->
            val time = totals.byLevel[level] ?: return@forEach
            levels.addView(Label(levels.context, theme, TextStyle.OVERLINE, p.textSecond).apply {
                text = resources.getString(R.string.stats_level, level.number)
                gravity = Gravity.CENTER
            }, spaced(theme, Metrics.SPACE_XL))
            val group = LinearLayout(levels.context).apply { orientation = LinearLayout.VERTICAL }
            StatTiles.lay(group, theme, listOf(
                StatTiles.Tile(count.passages.toString(), R.string.stats_passages),
                StatTiles.Tile(count.verses.toString(), R.string.stats_verses),
                StatTiles.Tile(clockTime(time.timeMs), R.string.stats_time_spent),
                StatTiles.Tile(clockTime(if (time.tests == 0) 0 else time.timeMs / time.tests), R.string.stats_level_test_time),
            ))
            levels.addView(group, spaced(theme, Metrics.SPACE_S))
        }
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
        val heading = Label(context, theme, TextStyle.TITLE).apply { setText(R.string.stats_title) }
        val calendarButton = IconButton(context, theme, clock, ClockIcon.of(p.text), R.string.stats_open_calendar) { calendar() }
        val top = ReportButton.titleRow(context, theme, clock, heading, report, listOf(calendarButton))
        body.addView(top)

        val score = Label(context, theme, TextStyle.DISPLAY).apply { textSize = SCORE_SIZE }
        this.score = score
        val scoreChange = Label(context, theme, TextStyle.HEADING, p.textSecond).apply {
            textSize = CHANGE_SIZE
            setPadding(theme.dp(Metrics.SPACE_XS), 0, 0, theme.dp(Metrics.SPACE_S))
        }
        this.scoreChange = scoreChange
        val numbers = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            addView(score)
            addView(scoreChange)
        }
        val hint = Label(context, theme, TextStyle.CAPTION_STRONG, p.textSecond).apply {
            text = HINT_MARK
            gravity = Gravity.CENTER
            background = theme.rounded(Color.TRANSPARENT, Metrics.CORNER_PILL).apply {
                setStroke(theme.dp(1), p.textSecond)
            }
        }
        val hintSide = theme.dp(HINT)
        val caption = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            minimumHeight = theme.dp(IconButton.SIZE)
            // The whole line opens the explanation, so the small "?" needs no touch target of its own.
            contentDescription = context.getString(R.string.stats_score_hint_open)
            isClickable = true
            isFocusable = true
            addView(Label(context, theme, TextStyle.BODY, p.textSecond).apply {
                setText(R.string.stats_score)
                textSize = CHANGE_SIZE
            })
            addView(hint, LinearLayout.LayoutParams(hintSide, hintSide).apply { marginStart = theme.dp(Metrics.SPACE_S) })
        }
        val scoreRow = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            visibility = View.INVISIBLE
            addView(numbers)
            addView(caption, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }
        this.scoreRow = scoreRow
        body.addView(scoreRow, spaced(theme, Metrics.SPACE_XXXL))
        val notLoaded = Label(context, theme, TextStyle.BODY, p.textSecond).apply {
            setText(R.string.stats_not_loaded)
            gravity = Gravity.CENTER
            visibility = View.GONE
        }
        this.notLoaded = notLoaded
        body.addView(notLoaded, spaced(theme, 0))

        val grid = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        this.grid = grid
        body.addView(grid, spaced(theme, Metrics.SPACE_XL))
        val levels = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        this.levels = levels
        body.addView(levels, spaced(theme, 0))

        val scroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            addView(body)
        }
        val root = FrameLayout(context).apply {
            setBackgroundColor(p.background)
            addView(scroll, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        }
        caption.setOnClickListener {
            if (canStepBack) return@setOnClickListener
            explanation = NoteDialog(context, theme, clock, R.string.stats_score_hint_title, R.string.stats_score_hint).also { it.showIn(root) }
        }
        // The window reaches under the navigation bar: the last numbers scroll up above it.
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

        parts = listOf(top, scoreRow, grid, levels)
        summary?.let(::show)
        return root
    }

    override fun parts(): List<View> = parts

    private fun reload() {
        val asked = ++loads
        load { loaded ->
            if (asked != loads) return@load
            loaded.onSuccess(::show).onFailure {
                Log.w(LOG_TAG, "Stats not loaded", it)
                // Numbers shown before stay; with none yet, a calm line says they could not be read.
                if (summary == null) notLoaded?.visibility = View.VISIBLE
            }
        }
    }

    private fun spaced(theme: Theme, top: Int) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
    ).apply { topMargin = theme.dp(top) }

    private companion object {
        const val LOG_TAG = "Stats"

        /** Room above the title for the status bar, in dp. */
        const val TOP = 48

        const val SCORE_SIZE = 50f
        const val CHANGE_SIZE = 20f

        /** The side of the "?" beside the score's caption, in dp. */
        const val HINT = 22
        const val HINT_MARK = "?"
    }
}
