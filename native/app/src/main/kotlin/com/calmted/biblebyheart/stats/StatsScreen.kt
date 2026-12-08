package com.calmted.biblebyheart.stats

import android.content.Context
import android.content.res.Resources
import android.graphics.Color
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
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.feedback.ReportButton
import com.calmted.biblebyheart.ui.art.RowIcons
import com.calmted.biblebyheart.ui.kit.Button
import com.calmted.biblebyheart.ui.kit.IconButton
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.kit.ListRow
import com.calmted.biblebyheart.ui.kit.NoteDialog
import com.calmted.biblebyheart.ui.kit.RowGroup
import com.calmted.biblebyheart.ui.kit.ScrollPosition
import com.calmted.biblebyheart.ui.motion.AnimatedValue
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Motion
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

/**
 * The totals of all training, top to bottom: the score large with how much it grew this month
 * beside it and an "i" that explains how it is counted, and a line of the verses and passages at
 * the top level; the days card (days in a row, the best run, days trained, a heatmap of the recent
 * weeks and a button to the calendar, which the whole card opens too); a bar per level of where
 * the passages stand; the records and the latest level-ups; the passages worth repeating soon; and
 * the time trained. No error counts.
 *
 * The first time the numbers are shown after the screen is built, they move in top to bottom: the
 * score opens at last month's value, its growth rises in beside it and the number counts up; then
 * the heatmap's cells pop in from the oldest week to today; then the level bars grow.
 *
 * [calendar] opens the calendar, [openLevel] the passages at a tapped level, [repeat] trains the
 * passages worth repeating soon, by id, and [report] opens the report form. [load] hands over the summary, on the
 * main thread, each time the screen comes into sight.
 */
class StatsScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    private val load: (onLoaded: (Result<StatsSummary>) -> Unit) -> Unit,
    val calendar: () -> Unit,
    val openLevel: (PassageLevel) -> Unit,
    val repeat: (passageIds: List<String>) -> Unit,
    val report: () -> Unit,
    restoredScrollY: Int = 0,
) : Screen() {
    private val scrollPosition = ScrollPosition(restoredScrollY)

    /** What the screen shows; null until it is first loaded. */
    var summary: StatsSummary? = null
        private set

    /** Counts the loads asked for, so only the newest one's answer is shown. */
    private var loads = 0

    private var view: Built? = null

    /** The views [show] fills, for the view built last. */
    private class Built(
        val theme: Theme,
        val score: Label,
        val scoreChange: Label,
        val topLine: Label,
        val notLoaded: Label,
        val inARow: Label,
        val best: Label,
        val trained: Label,
        val heatmap: Heatmap,
        val levelBars: LevelBars,
        val records: LinearLayout,
        val levelUps: LinearLayout,
        val repeatSection: LinearLayout,
        val dayTime: ListRow,
        val allTime: ListRow,
        val sessions: ListRow,
        val sections: List<View>,
    ) {
        /** Whether the numbers have moved in once; later loads only change them. */
        var moved = false

        /** The score's count and its growth's lift, while they move in. */
        var count: AnimatedValue? = null
        var lift: AnimatedValue? = null

        /** The start of the motion, waiting for the screen to finish moving in. */
        var start: Runnable? = null
    }

    /** The explanation of the score, while it is open or closing. */
    private var explanation: NoteDialog? = null

    /** Back closes the explanation of the score first. */
    override val canStepBack: Boolean
        get() = explanation?.let { it.isAttachedToWindow && !it.isClosing } == true

    override fun stepBack() {
        explanation?.close()
    }

    private var parts: List<View> = emptyList()

    override fun parts(): List<View> = parts

    /** Keeps the scroll position for the screen built again, such as after a change of language or theme. */
    override fun save(out: Bundle) = scrollPosition.save(out)

    /** Shows [summary]: the score, the days, the levels and the time. */
    fun show(summary: StatsSummary) {
        this.summary = summary
        scrollPosition.restoreAfterRows()
        val built = view ?: return
        val resources = built.score.resources
        val totals = summary.totals
        val top = summary.byLevel[PassageLevel.FIVE] ?: PassageCount(0, 0)
        built.topLine.text = resources.getString(
            R.string.stats_top_line,
            resources.getQuantityString(R.plurals.stats_verses_by_heart, top.verses, top.verses),
            resources.getQuantityString(R.plurals.stats_passages_at_top, top.passages, top.passages),
        )
        built.scoreChange.text = signed(totals.scoreChange)
        built.scoreChange.setTextColor(StatTiles.changeColor(built.theme, totals.scoreChange))
        built.scoreChange.visibility = if (totals.scoreChange == 0) View.GONE else View.VISIBLE
        val locale = resources.configuration.locales[0]
        built.inARow.text = String.format(locale, "%d", summary.days.inARow)
        built.best.text = String.format(locale, "%d", summary.days.best)
        built.trained.text = String.format(locale, "%d", summary.days.trained)
        built.heatmap.show(summary.days.recent)
        built.levelBars.show(summary.byLevel)
        showRecords(built, summary)
        showRepeat(built, summary)
        built.dayTime.setTrailing(value(built, duration(resources, totals.dayAverage.ms), totals.dayAverage.changePercent))
        built.allTime.setTrailing(value(built, duration(resources, totals.timeMs), null))
        built.sessions.setTrailing(value(built, String.format(locale, "%d", totals.sessions), null))
        built.notLoaded.visibility = View.GONE
        built.sections.forEach { it.visibility = View.VISIBLE }
        built.repeatSection.visibility = if (summary.repeat.isEmpty()) View.GONE else View.VISIBLE
        if (built.moved) {
            settle(built, totals)
        } else {
            built.moved = true
            moveIn(built, totals)
        }
    }

    /** Ends the motion where it would settle: a later load only changes the numbers. */
    private fun settle(built: Built, totals: AppTotals) {
        built.start?.let(built.score::removeCallbacks)
        built.start = null
        built.lift?.stop()
        built.count?.stop()
        built.scoreChange.alpha = 1f
        built.scoreChange.translationY = 0f
        built.score.text = grouped(totals.score)
        built.heatmap.settle()
        built.levelBars.settle()
    }

    /** The score's growth rises in and the score counts up, then the heatmap pops in, then the bars grow. */
    private fun moveIn(built: Built, totals: AppTotals) {
        val from = totals.score - totals.scoreChange
        built.score.text = grouped(from)
        val later = {
            built.heatmap.play { built.levelBars.grow() }
        }
        if (totals.scoreChange == 0) {
            val start = Runnable { later() }
            built.start = start
            built.score.postDelayed(start, Motion.AFTER_ENTER_MS)
            return
        }
        val rise = built.theme.dp(Motion.RISE)
        built.scoreChange.alpha = 0f
        built.scoreChange.translationY = rise
        val count = AnimatedValue(clock, from.toFloat(), COUNT_THRESHOLD) { built.score.text = grouped(it.roundToInt()) }
        built.count = count
        val lift = AnimatedValue(clock, 0f, LIFT_THRESHOLD) {
            built.scoreChange.alpha = it.coerceIn(0f, 1f)
            built.scoreChange.translationY = rise * (1f - it)
        }
        built.lift = lift
        val start = Runnable {
            built.start = null
            lift.animateTo(1f, Motion.MOVE) {
                count.animateTo(totals.score.toFloat(), Motion.GENTLE)
                later()
            }
        }
        built.start = start
        built.score.postDelayed(start, Motion.AFTER_ENTER_MS)
    }

    override fun createView(context: Context): View {
        val theme = theme()
        val p = theme.palette
        val edge = theme.dp(Metrics.SCREEN_EDGE)

        val body = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(edge, theme.dp(TOP), edge, theme.dp(Metrics.SPACE_XXXL))
        }
        val heading = Label(context, theme, TextStyle.TITLE).apply { setText(R.string.stats_title) }
        val top = ReportButton.titleRow(context, theme, clock, heading, report, emptyList())
        body.addView(top)

        val score = Label(context, theme, TextStyle.DISPLAY).apply { textSize = SCORE_SIZE }
        val scoreChange = Label(context, theme, TextStyle.HEADING, p.textSecond).apply {
            textSize = CHANGE_SIZE
            setPadding(theme.dp(Metrics.SPACE_XS), 0, 0, theme.dp(Metrics.SPACE_S))
        }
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
            // The whole line opens the explanation, so the small "i" needs no touch target of its own.
            contentDescription = context.getString(R.string.stats_score_hint_open)
            isClickable = true
            isFocusable = true
            addView(Label(context, theme, TextStyle.BODY, p.textSecond).apply {
                setText(R.string.stats_score)
                textSize = CHANGE_SIZE
            })
            addView(hint, LinearLayout.LayoutParams(hintSide, hintSide).apply { marginStart = theme.dp(Metrics.SPACE_S) })
        }
        val topLine = Label(context, theme, TextStyle.CAPTION, p.textSecond).apply { gravity = Gravity.CENTER }
        val scoreRow = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            visibility = View.INVISIBLE
            addView(numbers)
            addView(caption, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            addView(topLine)
        }
        body.addView(scoreRow, spaced(theme, Metrics.SPACE_XXXL))
        val notLoaded = Label(context, theme, TextStyle.BODY, p.textSecond).apply {
            setText(R.string.stats_not_loaded)
            gravity = Gravity.CENTER
            visibility = View.GONE
        }
        body.addView(notLoaded, spaced(theme, 0))

        val days = section(context)
        days.addView(RowGroup.heading(context, theme, context.getString(R.string.stats_days)), spaced(theme, Metrics.SPACE_XXL))
        val daysCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = theme.rounded(p.surface, Metrics.CORNER)
            setPadding(edge, theme.dp(Metrics.SPACE_L), edge, theme.dp(Metrics.SPACE_L))
            contentDescription = context.getString(R.string.stats_open_calendar)
            setOnClickListener { calendar() }
        }
        val tiles = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        val inARow = dayTile(context, theme, tiles, R.string.stats_in_a_row)
        val best = dayTile(context, theme, tiles, R.string.stats_best_streak)
        val trained = dayTile(context, theme, tiles, R.string.stats_days_trained)
        daysCard.addView(tiles)
        val heatmap = Heatmap(context, theme, clock)
        daysCard.addView(heatmap, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, theme.dp(HEATMAP)).apply {
            topMargin = theme.dp(Metrics.SPACE_L)
        })
        daysCard.addView(Button(context, theme, clock, Button.Kind.SECONDARY).apply {
            setText(R.string.stats_open_calendar)
            setOnClickListener { calendar() }
        }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, theme.dp(Metrics.BUTTON_HEIGHT)).apply {
            topMargin = theme.dp(Metrics.SPACE_L)
        })
        days.addView(daysCard, spaced(theme, Metrics.SPACE_S))
        body.addView(days)

        val levels = section(context)
        levels.addView(RowGroup.heading(context, theme, context.getString(R.string.stats_levels)), spaced(theme, Metrics.SPACE_XXL))
        val levelBars = LevelBars(context, theme, clock).apply { onLevelTap = openLevel }
        val levelsCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = theme.rounded(p.surface, Metrics.CORNER)
            setPadding(edge, theme.dp(Metrics.SPACE_L), edge, theme.dp(Metrics.SPACE_L))
            addView(levelBars)
        }
        levels.addView(levelsCard, spaced(theme, Metrics.SPACE_S))
        body.addView(levels)

        val records = section(context)
        body.addView(records)
        val levelUps = section(context)
        body.addView(levelUps)
        val repeatSection = section(context)
        body.addView(repeatSection)

        val time = section(context)
        val dayTime = RowGroup.row(context, theme, RowIcons.of(RowIcons.CLOCK, p.accent), context.getString(R.string.stats_day_time))
        val allTime = RowGroup.row(context, theme, RowIcons.of(RowIcons.HOURGLASS, p.accent), context.getString(R.string.stats_all_time))
        val sessions = RowGroup.row(context, theme, RowIcons.of(RowIcons.SESSIONS, p.accent), context.getString(R.string.stats_sessions))
        RowGroup.addTo(time, theme, context.getString(R.string.stats_time), listOf(dayTime, allTime, sessions))
        body.addView(time)

        val scroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            addView(body)
        }
        scrollPosition.attach(scroll)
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

        val built = Built(
            theme, score, scoreChange, topLine, notLoaded, inARow, best, trained, heatmap, levelBars, records, levelUps,
            repeatSection, dayTime, allTime, sessions, listOf(scoreRow, days, levels, records, levelUps, time),
        )
        view = built
        parts = listOf(top, scoreRow, days, levels, records, levelUps, repeatSection, time)
        summary?.let(::show)
        return root
    }

    private fun reload() {
        val asked = ++loads
        load { loaded ->
            if (asked != loads) return@load
            loaded.onSuccess(::show).onFailure {
                Log.w(LOG_TAG, "Stats not loaded", it)
                // Numbers shown before stay; with none yet, a calm line says they could not be read.
                if (summary == null) view?.notLoaded?.visibility = View.VISIBLE
            }
        }
    }

    /** Fills the records card and the recent level-ups of [summary]; both are rebuilt on each load. */
    private fun showRecords(built: Built, summary: StatsSummary) {
        val context = built.score.context
        val theme = built.theme
        val resources = built.score.resources
        val locale = resources.configuration.locales[0]
        val records = summary.records
        val none = resources.getString(R.string.stats_none)
        val streak = records.bestStreak
        val days = streak?.days ?: 0
        val longest = records.longestTraining
        val most = records.mostLevelUps
        val rows = mutableListOf<View>(
            record(
                context, theme, RowIcons.FLAME, R.string.stats_record_best_streak,
                resources.getQuantityString(R.plurals.stats_days_count, days, days),
                streak?.let { dayLabel(it.last, summary.today, locale) },
            ),
            record(
                context, theme, RowIcons.CROWN, R.string.stats_record_mastered,
                String.format(locale, "%d", summary.byLevel.getValue(PassageLevel.FIVE).passages),
                resources.getString(R.string.stats_record_at_top),
            ),
            record(
                context, theme, RowIcons.CLOCK, R.string.stats_record_longest,
                longest?.let { duration(resources, it.value) } ?: none,
                longest?.let { dayLabel(it.day, summary.today, locale) },
            ),
            record(
                context, theme, RowIcons.LEVEL, R.string.stats_record_most_levels,
                most?.let { String.format(locale, "%d", it.value) } ?: none,
                most?.let { dayLabel(it.day, summary.today, locale) },
            ),
        )
        records.nextVerses?.let { target ->
            rows += nextMilestone(context, theme, summary.byLevel.getValue(PassageLevel.FIVE).verses, target, resources, locale)
        }
        built.records.removeAllViews()
        RowGroup.addTo(built.records, theme, resources.getString(R.string.stats_records), rows)

        built.levelUps.removeAllViews()
        if (records.recentLevelUps.isNotEmpty()) {
            RowGroup.addTo(
                built.levelUps, theme, resources.getString(R.string.stats_recent_level_ups),
                records.recentLevelUps.map { levelUp(context, theme, it, summary.today, resources, locale) },
            )
        }
    }

    /**
     * Fills the worth-repeating section of [summary]: each passage with the words that slipped, and
     * one button naming them that repeats them all. Rebuilt on each load; hidden when none.
     */
    private fun showRepeat(built: Built, summary: StatsSummary) {
        val section = built.repeatSection
        section.removeAllViews()
        val toRepeat = summary.repeat
        if (toRepeat.isEmpty()) return
        val context = section.context
        val theme = built.theme
        val resources = section.resources
        val rows = toRepeat.map { passage ->
            ListRow(context, theme).apply {
                title = passage.address
                if (passage.slippedWords.isNotEmpty()) {
                    subtitle = resources.getString(R.string.finish_slipped_words, passage.slippedWords.joinToString(", "))
                }
            }
        }
        RowGroup.addTo(section, theme, resources.getString(R.string.finish_worth_repeating), rows)
        val ids = toRepeat.map { it.id }
        val count = toRepeat.size
        val label = if (count == 1) {
            resources.getString(R.string.finish_repeat_one, toRepeat[0].address)
        } else {
            resources.getQuantityString(R.plurals.stats_repeat_weakest, count, count)
        }
        section.addView(
            Button(context, theme, clock, Button.Kind.SECONDARY).apply {
                text = label
                setOnClickListener { repeat(ids) }
            },
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, theme.dp(Metrics.BUTTON_HEIGHT)).apply {
                topMargin = theme.dp(Metrics.SPACE_L)
            },
        )
    }

    /** A record: its [title], its [value] at the end and the [subtitle] under the title, the day it was set. */
    private fun record(context: Context, theme: Theme, icon: String, title: Int, value: String, subtitle: String?): ListRow =
        RowGroup.row(context, theme, RowIcons.of(icon, theme.palette.accent), context.getString(title)).apply {
            this.subtitle = subtitle
            setTrailing(Label(context, theme, TextStyle.BODY_STRONG).apply { text = value })
        }

    /** The next verse step: its name, a bar of the way there and "34 of 50". */
    private fun nextMilestone(context: Context, theme: Theme, verses: Int, target: Int, resources: Resources, locale: Locale): View =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            val edge = theme.dp(Metrics.SCREEN_EDGE)
            setPadding(edge, theme.dp(Metrics.SPACE_M), edge, theme.dp(Metrics.SPACE_L))
            val words = resources.getQuantityString(R.plurals.stats_verses_by_heart, target, target)
            addView(Label(context, theme, TextStyle.BODY_STRONG).apply { text = resources.getString(R.string.stats_next_milestone, words) })
            addView(
                GoalBar(context, theme, verses.toFloat() / target),
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, theme.dp(GOAL_HEIGHT)).apply { topMargin = theme.dp(Metrics.SPACE_S) },
            )
            addView(
                Label(context, theme, TextStyle.CAPTION, theme.palette.textSecond).apply {
                    text = resources.getString(R.string.stats_milestone_progress, verses, target)
                },
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = theme.dp(Metrics.SPACE_XS) },
            )
        }

    /** A recent level-up: the passage's [up] name, the day it rose on (today, yesterday or the date), its level as dots. */
    private fun levelUp(context: Context, theme: Theme, up: LevelUp, today: LocalDate, resources: Resources, locale: Locale): ListRow =
        ListRow(context, theme).apply {
            title = up.name
            subtitle = when (up.day) {
                today -> resources.getString(R.string.stats_day_today)
                today.minusDays(1) -> resources.getString(R.string.stats_day_yesterday)
                else -> dayLabel(up.day, today, locale)
            }
            addView(
                LevelDots(context, theme, up.level.number),
                0,
                LinearLayout.LayoutParams(theme.dp(RowGroup.ICON), theme.dp(RowGroup.ICON)).apply { marginEnd = theme.dp(Metrics.SPACE_L) },
            )
            setTrailing(Label(context, theme, TextStyle.CAPTION_STRONG, theme.palette.accent).apply {
                text = resources.getString(R.string.stats_level, up.level.number)
            })
        }

    /** A part of the page, hidden until the numbers are read. */
    private fun section(context: Context) = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        visibility = View.INVISIBLE
    }

    /** A number of the days card, large in the accent over its [caption], in a third of [row]; returns the number. */
    private fun dayTile(context: Context, theme: Theme, row: LinearLayout, caption: Int): Label {
        val number = Label(context, theme, TextStyle.DISPLAY, theme.palette.accent).apply { gravity = Gravity.CENTER }
        row.addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            addView(number)
            addView(Label(context, theme, TextStyle.CAPTION, theme.palette.textSecond).apply {
                setText(caption)
                gravity = Gravity.CENTER
            })
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        return number
    }

    /** A row's value at its end, with [changePercent] beside it when it moved. */
    private fun value(built: Built, text: String, changePercent: Int?): View {
        val context = built.score.context
        val theme = built.theme
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(Label(context, theme, TextStyle.BODY_STRONG).apply { this.text = text })
            if (changePercent != null && changePercent != 0) {
                addView(Label(context, theme, TextStyle.CAPTION_STRONG, StatTiles.changeColor(theme, changePercent)).apply {
                    this.text = resources.getString(R.string.stats_percent, signed(changePercent))
                    setPadding(theme.dp(Metrics.SPACE_XS), 0, 0, 0)
                })
            }
        }
    }

    private fun duration(resources: Resources, ms: Long): String {
        val (hours, minutes) = hoursAndMinutes(ms)
        return if (hours == 0L) {
            resources.getString(R.string.stats_minutes, minutes)
        } else {
            resources.getString(R.string.stats_hours_minutes, hours, minutes)
        }
    }

    private fun spaced(theme: Theme, top: Int) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
    ).apply { topMargin = theme.dp(top) }

    private companion object {
        const val LOG_TAG = "Stats"

        /** Room above the title for the status bar, in dp. */
        const val TOP = 48

        /** The height of the next verse step's bar, in dp. */
        const val GOAL_HEIGHT = 10

        const val SCORE_SIZE = 50f
        const val CHANGE_SIZE = 20f

        /** The side of the "i" beside the score's caption, in dp. */
        const val HINT = 22
        const val HINT_MARK = "i"

        /** The heatmap's height, in dp: seven rows of days under the months' names. */
        const val HEATMAP = 150

        const val COUNT_THRESHOLD = 0.5f
        const val LIFT_THRESHOLD = 0.002f

        /** The score with its thousands apart by a space, "1 284". */
        fun grouped(n: Int): String = String.format(Locale.ROOT, "%,d", n).replace(',', ' ')
    }
}
