package com.calmted.biblebyheart.training

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Space
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.feedback.ReportButton
import com.calmted.biblebyheart.ui.kit.Button
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.kit.PressScale
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * The end of a training session, [sessionId]: "Well done", how long it took and how many passages,
 * the days trained in a row in amber, then a row for each passage trained, with its level as five
 * small steps and its minutes. A passage that slipped says it is worth repeating soon, with the
 * words that slipped. No count of slips anywhere. Continue, in thumb reach, runs [continueOn]; a
 * tap on a row runs [open] with its passage's id, and the bug [report].
 *
 * [load] hands over the summary, on the main thread, each time the screen comes into sight, so a
 * level changed in a passage opened from here shows on the way back.
 */
class FinishScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    val sessionId: String,
    private val load: (onLoaded: (Result<FinishSummary>) -> Unit) -> Unit,
    val continueOn: () -> Unit,
    val open: (passageId: String) -> Unit,
    val report: () -> Unit,
) : Screen() {
    /** What the screen shows; null until it is first loaded. */
    var summary: FinishSummary? = null
        private set

    /** Counts the loads asked for, so only the newest one's answer is shown. */
    private var loads = 0

    private var builtTheme: Theme? = null
    private var line: Label? = null
    private var days: Label? = null
    private var trained: LinearLayout? = null
    private var parts: List<View> = emptyList()

    override fun save(out: Bundle) {
        out.putString(SESSION_ID, sessionId)
    }

    /** Shows [summary]: the line about the session, the days in a row and the passages. */
    fun show(summary: FinishSummary) {
        this.summary = summary
        val theme = builtTheme ?: return
        val trained = trained ?: return
        val resources = trained.resources
        val minutes = FinishSummary.minutes(summary.timeMs)
        line?.let {
            it.text = resources.getString(
                R.string.finish_time_and_passages,
                resources.getQuantityString(R.plurals.finish_minutes, minutes, minutes),
                resources.getQuantityString(R.plurals.finish_passages, summary.passages.size, summary.passages.size),
            )
            // A session with no passage left to show has nothing to sum up.
            it.visibility = if (summary.passages.isEmpty()) View.INVISIBLE else View.VISIBLE
        }
        days?.let {
            it.text = resources.getQuantityString(R.plurals.finish_days_in_a_row, summary.streak.days, summary.streak.days)
            it.visibility = if (summary.streak.days > 0) View.VISIBLE else View.GONE
        }
        trained.removeAllViews()
        if (summary.passages.isEmpty()) return
        trained.addView(Label(trained.context, theme, TextStyle.OVERLINE, theme.palette.textSecond).apply {
            setText(R.string.finish_trained)
        })
        summary.passages.forEach { passage -> trained.addView(row(trained.context, theme, passage), spaced(theme, Metrics.SPACE_S)) }
    }

    override fun createView(context: Context): View {
        val theme = theme()
        builtTheme = theme
        val p = theme.palette
        val edge = theme.dp(Metrics.SCREEN_EDGE)

        val body = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(edge, theme.dp(TOP), edge, theme.dp(Metrics.SPACE_XL))
        }
        val top = ReportButton.titleRow(context, theme, clock, Space(context), report)
        body.addView(top)
        val title = Label(context, theme, TextStyle.TITLE).apply {
            setText(R.string.finish_title)
            textSize = TITLE_SIZE
            gravity = Gravity.CENTER
        }
        body.addView(title, spaced(theme, Metrics.SPACE_XL))
        val line = Label(context, theme, TextStyle.BODY, p.textSecond).apply {
            gravity = Gravity.CENTER
            visibility = View.INVISIBLE
        }
        this.line = line
        body.addView(line, spaced(theme, Metrics.SPACE_S))
        val days = Label(context, theme, TextStyle.OVERLINE, p.accent).apply {
            gravity = Gravity.CENTER
            visibility = View.INVISIBLE
        }
        this.days = days
        body.addView(days, spaced(theme, Metrics.SPACE_XS))
        val trained = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        this.trained = trained
        body.addView(trained, spaced(theme, Metrics.SPACE_XXL))

        val scroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            addView(body)
        }
        val footer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(p.background)
            addView(Button(context, theme, clock).apply {
                setText(R.string.finish_continue)
                setOnClickListener { continueOn() }
            })
        }
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(p.background)
            addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
            addView(footer, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }
        // The window reaches under the navigation bar: Continue stays above it.
        val bottom = theme.dp(Metrics.SPACE_XXXL)
        footer.setPadding(edge, theme.dp(Metrics.SPACE_M), edge, bottom)
        root.setOnApplyWindowInsetsListener { _, insets ->
            val bar = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                insets.getInsets(WindowInsets.Type.navigationBars()).bottom
            } else {
                0
            }
            footer.setPadding(edge, theme.dp(Metrics.SPACE_M), edge, bottom + bar)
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

        parts = listOf(top, title, line, days, trained, footer)
        summary?.let(::show)
        return root
    }

    override fun parts(): List<View> = parts

    private fun reload() {
        val asked = ++loads
        load { loaded ->
            if (asked != loads) return@load
            loaded.onSuccess(::show).onFailure { Log.w(LOG_TAG, "Finish summary not loaded", it) }
        }
    }

    /** One trained passage: its address, its level as small steps and its minutes; a red line if worth repeating. */
    private fun row(context: Context, theme: Theme, passage: FinishedPassage): View {
        val p = theme.palette
        val row = Row(context, clock).apply {
            orientation = LinearLayout.VERTICAL
            val pad = theme.dp(Metrics.SPACE_L)
            setPadding(pad, theme.dp(Metrics.SPACE_M), pad, theme.dp(Metrics.SPACE_M))
            background = theme.rounded(p.surface, Metrics.CORNER)
            setOnClickListener { open(passage.id) }
        }
        val top = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        top.addView(
            Label(context, theme, TextStyle.BODY_STRONG).apply { text = passage.address },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
        )
        top.addView(steps(context, theme, passage))
        top.addView(
            Label(context, theme, TextStyle.CAPTION, p.textSecond).apply {
                text = resources.getString(R.string.finish_row_minutes, FinishSummary.minutes(passage.timeMs))
                gravity = Gravity.END
            },
            LinearLayout.LayoutParams(theme.dp(MINUTES_WIDTH), LinearLayout.LayoutParams.WRAP_CONTENT),
        )
        row.addView(top)
        if (passage.worthRepeating) {
            row.addView(
                Label(context, theme, TextStyle.CAPTION_STRONG, p.attention).apply { setText(R.string.finish_worth_repeating) },
                spaced(theme, Metrics.SPACE_XS),
            )
            if (passage.slippedWords.isNotEmpty()) {
                row.addView(Label(context, theme, TextStyle.SCRIPTURE, p.textSecond).apply {
                    text = resources.getString(R.string.finish_slipped_words, passage.slippedWords.joinToString(", "))
                    textSize = SLIPPED_SIZE
                })
            }
        }
        return row
    }

    /** Five small round steps: up to the passage's level filled, up to its highest earned ringed, the rest empty. */
    private fun steps(context: Context, theme: Theme, passage: FinishedPassage): View = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        contentDescription = resources.getString(R.string.passage_editor_level_step, passage.level)
        val size = theme.dp(STEP)
        val radius = STEP / 2f
        (1..PassageLevel.entries.size).forEach { step ->
            addView(View(context).apply {
                background = when {
                    step <= passage.level -> theme.gradient(radius)
                    step <= passage.maxLevel -> theme.gradientOutline(radius)
                    else -> theme.rounded(theme.palette.emptyMark, radius)
                }
            }, LinearLayout.LayoutParams(size, size).apply { marginStart = theme.dp(STEP_GAP) })
        }
    }

    private fun spaced(theme: Theme, topDp: Int) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
    ).apply { topMargin = theme.dp(topDp) }

    /** A passage's row, which sinks under the finger. */
    private class Row(context: Context, clock: FrameClock) : LinearLayout(context) {
        private val press = PressScale(this, clock, ViewConfiguration.get(context).scaledTouchSlop.toFloat())

        override fun onTouchEvent(event: MotionEvent): Boolean {
            press.onTouchEvent(event)
            return super.onTouchEvent(event)
        }

        /** The platform clicks through here from its own touch handling, called above. */
        override fun performClick(): Boolean = super.performClick()

        override fun getAccessibilityClassName(): CharSequence = android.widget.Button::class.java.name
    }

    companion object {
        private const val LOG_TAG = "Finish"
        private const val SESSION_ID = "sessionId"

        /** Room above the top row for the status bar, in dp. */
        private const val TOP = 48

        /** The heading's size, larger than a screen title's: the session is done. */
        private const val TITLE_SIZE = 32f

        /** The slipped words' size: scripture, but quieter than a passage read in full. */
        private const val SLIPPED_SIZE = 15f

        /** A level step's side and the room before it, in dp. */
        private const val STEP = 8
        private const val STEP_GAP = 3

        /** The minutes' column, in dp. */
        private const val MINUTES_WIDTH = 48

        /** The session id saved in [state]; empty when there is none. */
        fun sessionId(state: Bundle): String = state.getString(SESSION_ID).orEmpty()
    }
}
