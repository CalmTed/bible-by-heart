package com.calmted.biblebyheart.training

import android.content.Context
import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Space
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.data.LevelTarget
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.feedback.ReportButton
import com.calmted.biblebyheart.stats.DaysInARow
import com.calmted.biblebyheart.stats.MilestoneText
import com.calmted.biblebyheart.stats.duration
import com.calmted.biblebyheart.ui.art.ArtworkView
import com.calmted.biblebyheart.ui.art.TrophyCup
import com.calmted.biblebyheart.ui.kit.BottomInset
import com.calmted.biblebyheart.ui.kit.Button
import com.calmted.biblebyheart.ui.kit.Card
import com.calmted.biblebyheart.ui.kit.Confetti
import com.calmted.biblebyheart.ui.kit.HappyVibration
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.kit.PressScale
import com.calmted.biblebyheart.ui.kit.ScrollPosition
import com.calmted.biblebyheart.ui.kit.TopInset
import com.calmted.biblebyheart.ui.kit.TouchPoint
import com.calmted.biblebyheart.ui.motion.AnimatedValue
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Motion
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * The end of a training session, [sessionId]: "Well done", how long it took and how many passages,
 * the days trained in a row in amber, and a block celebrating the milestone the session reached,
 * if any, which bursts confetti with a happy vibration as often as it is tapped; then a row for each passage trained, with its level as five
 * small steps and its minutes. A passage that slipped says it is worth repeating soon, with the
 * words that slipped. No count of slips anywhere. Continue, in thumb reach, runs [continueOn]; above
 * it, only when some passage is worth repeating, Repeat … now runs [repeat] with those passages' ids.
 * A tap on a row runs [open] with its passage's id, and the bug [report].
 *
 * A level earned in the session is offered at once in a card with a gradient outline, one card for
 * all such passages: its choice runs [takeLevels] with their ids, which calls back once they are
 * stored, and the card settles into a quiet one saying they are at their new levels; Not yet puts
 * the card away for this screen, [declined], and leaves each level offered on its passage. A level
 * taken by itself is only said, in the quiet card. After the first one, a card under it asks how far
 * levels rise by themselves; a choice runs [chooseTarget], which calls back once it is stored, and the
 * card goes.
 *
 * [load] hands over the summary, on the main thread, each time the screen comes into sight, so a
 * level changed in a passage opened from here shows on the way back.
 */
class FinishScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    val sessionId: String,
    declined: Boolean,
    private val load: (onLoaded: (Result<FinishSummary>) -> Unit) -> Unit,
    val continueOn: () -> Unit,
    val repeat: (passageIds: List<String>) -> Unit,
    val open: (passageId: String) -> Unit,
    val takeLevels: (passageIds: List<String>, onStored: () -> Unit) -> Unit,
    val chooseTarget: (target: LevelTarget, onStored: () -> Unit) -> Unit,
    /** Allow or Later was chosen for the request to allow notifications; the answer is stored by the caller. */
    val notifications: (allow: Boolean) -> Unit,
    val report: () -> Unit,
    restoredScrollY: Int = 0,
) : Screen() {
    private val scrollPosition = ScrollPosition(restoredScrollY)

    /** Not yet was chosen for the levels offered: they are no longer offered on this screen. */
    var declined: Boolean = declined
        private set

    /** Allow or Later was chosen on this screen: the request is no longer shown here. */
    private var notificationsAnswered = false

    /** What the screen shows; null until it is first loaded. */
    var summary: FinishSummary? = null
        private set

    /** Counts the loads asked for, so only the newest one's answer is shown. */
    private var loads = 0

    private var builtTheme: Theme? = null
    private var line: Label? = null
    private var days: Label? = null
    private var celebration: Button? = null
    private var confetti: Confetti? = null
    private var celebrationTouch = TouchPoint()
    private var trained: LinearLayout? = null
    private var levels: LinearLayout? = null
    private var repeatButton: Button? = null

    /** The levels' height while it settles after a choice; null when it is not settling. */
    private var levelsHeight: AnimatedValue? = null

    /** The next summary shown settles the levels into their new height instead of jumping. */
    private var settleNext = false
    private var parts: List<View> = emptyList()

    override fun save(out: Bundle) {
        out.putString(SESSION_ID, sessionId)
        out.putBoolean(DECLINED, declined)
        scrollPosition.save(out)
    }

    /** Shows [summary]: the line about the session, the days in a row and the passages. */
    fun show(summary: FinishSummary) {
        this.summary = summary
        scrollPosition.restoreAfterRows()
        val theme = builtTheme ?: return
        val trained = trained ?: return
        val resources = trained.resources
        line?.let {
            it.text = resources.getString(
                R.string.finish_time_and_passages,
                resources.duration(summary.timeMs),
                resources.getQuantityString(R.plurals.finish_passages, summary.passages.size, summary.passages.size),
            )
            // A session with no passage left to show has nothing to sum up.
            it.visibility = if (summary.passages.isEmpty()) View.INVISIBLE else View.VISIBLE
        }
        days?.let {
            it.text = DaysInARow.text(resources, summary.streak.days)
            it.visibility = if (summary.streak.days > 0) View.VISIBLE else View.GONE
        }
        celebration?.let { block ->
            val milestone = summary.milestone
            block.text = milestone?.let { MilestoneText.celebration(block.resources, it) }.orEmpty()
            block.visibility = if (milestone == null) View.GONE else View.VISIBLE
        }
        showRepeat(summary)
        if (settleNext) {
            settleNext = false
            settleLevels { showLevels(theme, summary) }
        } else {
            showLevels(theme, summary)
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
            setPadding(edge, theme.dp(TopInset.GAP), edge, theme.dp(Metrics.SPACE_XL))
        }
        val top = ReportButton.titleRow(context, theme, clock, Space(context), report)
        body.addView(top)
        val cup = ArtworkView(context, TrophyCup.of(p.trophy), theme.dp(CUP_SIZE))
        body.addView(cup, LinearLayout.LayoutParams(theme.dp(CUP_SIZE), theme.dp(CUP_SIZE)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
        })
        val title = Label(context, theme, TextStyle.TITLE).apply {
            setText(R.string.finish_title)
            textSize = TITLE_SIZE
            gravity = Gravity.CENTER
        }
        body.addView(title, spaced(theme, Metrics.SPACE_M))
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
        val celebration = Button(context, theme, clock, Button.Kind.SECONDARY).apply {
            visibility = View.GONE
            setOnClickListener { celebrate() }
        }
        celebrationTouch = TouchPoint.of(celebration)
        this.celebration = celebration
        body.addView(celebration, spaced(theme, Metrics.SPACE_L))
        val levels = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }
        this.levels = levels
        body.addView(levels, spaced(theme, 0))
        val trained = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        this.trained = trained
        body.addView(trained, spaced(theme, Metrics.SPACE_XXL))

        val scroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            isFillViewport = true
            addView(body)
        }
        scrollPosition.attach(scroll)
        TopInset.scrollClear(scroll)
        val repeatButton = Button(context, theme, clock, Button.Kind.SECONDARY).apply {
            visibility = View.GONE
            setOnClickListener { summary?.let { shown -> repeat(shown.toRepeat.map { it.id }) } }
        }
        this.repeatButton = repeatButton
        val footer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(p.background)
            // Hidden, the button takes no room, its margin above Continue neither.
            addView(repeatButton, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { bottomMargin = theme.dp(Metrics.SPACE_S) })
            addView(Button(context, theme, clock).apply {
                setText(R.string.finish_continue)
                setOnClickListener { continueOn() }
            })
        }
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
            addView(footer, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }
        val confetti = Confetti(context, theme, clock)
        this.confetti = confetti
        val root = FrameLayout(context).apply {
            setBackgroundColor(p.background)
            addView(column, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
            addView(confetti, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        }
        // The window reaches under the navigation bar: Continue stays above it.
        BottomInset.follow(root) { bar, _ -> footer.setPadding(edge, theme.dp(Metrics.SPACE_M), edge, theme.dp(BottomInset.GAP) + bar) }
        root.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) = reload()

            override fun onViewDetachedFromWindow(view: View) {}
        })

        parts = listOf(top, cup, title, line, days, celebration, levels, trained, footer)
        summary?.let(::show)
        return root
    }

    override fun parts(): List<View> = parts

    /** Bursts confetti from the celebration block, with a happy vibration when the person lets the app vibrate. */
    fun celebrate() {
        val block = celebration ?: return
        val confetti = confetti ?: return
        confetti.burstFrom(block, celebrationTouch)
        if (summary?.haptics != false) HappyVibration.play(block.context)
    }

    private fun reload() {
        val asked = ++loads
        load { loaded ->
            if (asked != loads) return@load
            loaded.onSuccess(::show).onFailure {
                settleNext = false
                Log.w(LOG_TAG, "Finish summary not loaded", it)
            }
        }
    }

    /**
     * Repeat … now above Continue, only when some passage is worth repeating: named by its address
     * when it is one, else by how many there are.
     */
    private fun showRepeat(summary: FinishSummary) {
        val button = repeatButton ?: return
        val toRepeat = summary.toRepeat
        val resources = button.resources
        button.text = when (toRepeat.size) {
            0 -> ""
            1 -> resources.getString(R.string.finish_repeat_one, toRepeat[0].address)
            else -> resources.getQuantityString(R.plurals.finish_repeat_these, toRepeat.size, toRepeat.size)
        }
        button.visibility = if (toRepeat.isEmpty()) View.GONE else View.VISIBLE
    }

    /** The levels earned in the session: the card offering them, unless [declined], and the quiet one saying those taken. */
    private fun showLevels(theme: Theme, summary: FinishSummary) {
        val levels = levels ?: return
        levels.removeAllViews()
        if (summary.askNotifications && !notificationsAnswered) {
            levels.addView(notificationsCard(levels.context, theme), spaced(theme, Metrics.SPACE_XXL))
        }
        val offered = if (declined) emptyList() else summary.offered
        if (offered.isNotEmpty()) levels.addView(offerCard(levels.context, theme, offered), spaced(theme, Metrics.SPACE_XXL))
        if (summary.risen.isNotEmpty()) levels.addView(risenCard(levels.context, theme, summary.risen), spaced(theme, Metrics.SPACE_XXL))
        if (summary.askLevelTarget) levels.addView(targetCard(levels.context, theme), spaced(theme, Metrics.SPACE_XXL))
        levels.visibility = if (levels.childCount == 0) View.GONE else View.VISIBLE
    }

    /** The request to allow notifications, with the reason for it: reminders need them to show. */
    private fun notificationsCard(context: Context, theme: Theme): View {
        val card = Card(context, theme)
        card.addView(Label(context, theme, TextStyle.HEADING).apply { setText(R.string.finish_notifications_title) })
        card.addView(Label(context, theme, TextStyle.BODY, theme.palette.textSecond).apply {
            setText(R.string.finish_notifications_line)
        }, spaced(theme, Metrics.SPACE_XS))
        val allow = Button(context, theme, clock).apply {
            setText(R.string.finish_notifications_allow)
            setOnClickListener { answerNotifications(true, theme) }
        }
        val later = Button(context, theme, clock, Button.Kind.SECONDARY).apply {
            setText(R.string.finish_notifications_later)
            setOnClickListener { answerNotifications(false, theme) }
        }
        val buttons = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        buttons.addView(later, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, NOT_YET_SHARE))
        buttons.addView(allow, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, TAKE_SHARE).apply {
            marginStart = theme.dp(Metrics.SPACE_S)
        })
        card.addView(buttons, spaced(theme, Metrics.SPACE_L))
        return card
    }

    private fun answerNotifications(allow: Boolean, theme: Theme) {
        notificationsAnswered = true
        notifications(allow)
        summary?.let { shown -> settleLevels { showLevels(theme, shown) } }
    }

    /**
     * The levels earned and not yet taken, in a card with a gradient outline: for one passage the
     * steps, why it is ready and Train at level N beside Not yet; for several a row each and one
     * choice for all of them.
     */
    private fun offerCard(context: Context, theme: Theme, offered: List<FinishedPassage>): View {
        val p = theme.palette
        val resources = context.resources
        val card = Card(context, theme).apply { background = theme.gradientOutline(Metrics.CORNER) }
        val one = offered.singleOrNull()
        card.addView(Label(context, theme, TextStyle.OVERLINE, p.accent).apply {
            setText(if (one != null) R.string.finish_new_level else R.string.finish_new_levels)
        })
        card.addView(Label(context, theme, TextStyle.HEADING).apply {
            text = if (one != null) {
                resources.getString(R.string.finish_ready_for_level, one.address, one.maxLevel)
            } else {
                resources.getString(R.string.finish_ready_for_levels)
            }
        }, spaced(theme, Metrics.SPACE_XS))
        val ids = offered.map { it.id }
        val take = Button(context, theme, clock).apply {
            text = if (one != null) {
                resources.getString(R.string.finish_train_at_level, one.maxLevel)
            } else {
                resources.getString(R.string.finish_train_at_levels)
            }
            setOnClickListener {
                isEnabled = false
                takeLevels(ids) {
                    settleNext = true
                    reload()
                }
            }
        }
        val notYet = Button(context, theme, clock, Button.Kind.SECONDARY).apply {
            setText(R.string.finish_not_yet)
            setOnClickListener {
                declined = true
                summary?.let { shown -> settleLevels { showLevels(theme, shown) } }
            }
        }
        if (one != null) {
            card.addView(steps(context, theme, one, big = true), spaced(theme, Metrics.SPACE_M))
            card.addView(Label(context, theme, TextStyle.BODY, p.textSecond).apply {
                val runs = TestRules.PERFECT_RUN_TO_LEVEL_UP
                text = resources.getQuantityString(R.plurals.finish_level_why, runs, runs, one.maxLevel)
            }, spaced(theme, Metrics.SPACE_M))
            val buttons = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
            buttons.addView(notYet, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, NOT_YET_SHARE))
            buttons.addView(take, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, TAKE_SHARE).apply {
                marginStart = theme.dp(Metrics.SPACE_S)
            })
            card.addView(buttons, spaced(theme, Metrics.SPACE_L))
        } else {
            offered.forEach { card.addView(levelRow(context, theme, it), spaced(theme, Metrics.SPACE_M)) }
            card.addView(take, spaced(theme, Metrics.SPACE_L))
            card.addView(notYet, spaced(theme, Metrics.SPACE_S))
        }
        return card
    }

    /** The levels earned and taken, only said in a quiet card: the steps for one passage, a row each for several. */
    private fun risenCard(context: Context, theme: Theme, risen: List<FinishedPassage>): View {
        val p = theme.palette
        val resources = context.resources
        val card = Card(context, theme)
        val one = risen.singleOrNull()
        card.addView(Label(context, theme, TextStyle.OVERLINE, p.accent).apply {
            setText(if (one != null) R.string.finish_new_level else R.string.finish_new_levels)
        })
        card.addView(Label(context, theme, TextStyle.HEADING).apply {
            text = if (one != null) {
                resources.getString(R.string.finish_at_level_now, one.address, one.level)
            } else {
                resources.getString(R.string.finish_at_levels_now)
            }
        }, spaced(theme, Metrics.SPACE_XS))
        if (one != null) {
            card.addView(steps(context, theme, one, big = true), spaced(theme, Metrics.SPACE_M))
        } else {
            risen.forEach { card.addView(levelRow(context, theme, it), spaced(theme, Metrics.SPACE_M)) }
        }
        return card
    }

    /** The question how far levels rise by themselves, in a card with a gradient outline: one button a target. */
    private fun targetCard(context: Context, theme: Theme): View {
        val p = theme.palette
        val card = Card(context, theme).apply { background = theme.gradientOutline(Metrics.CORNER) }
        card.addView(Label(context, theme, TextStyle.HEADING).apply { setText(R.string.level_target_title) })
        card.addView(Label(context, theme, TextStyle.BODY, p.textSecond).apply {
            setText(R.string.level_target_line)
        }, spaced(theme, Metrics.SPACE_XS))
        val buttons = LevelTarget.entries.map { target ->
            Button(context, theme, clock, Button.Kind.SECONDARY).apply { text = LevelTargetText.choice(resources, target) }
        }
        buttons.forEachIndexed { index, button ->
            button.setOnClickListener {
                buttons.forEach { it.isEnabled = false }
                chooseTarget(LevelTarget.entries[index]) {
                    settleNext = true
                    reload()
                }
            }
            card.addView(button, spaced(theme, if (index == 0) Metrics.SPACE_L else Metrics.SPACE_S))
        }
        return card
    }

    /** One passage in a card of several: its address, its level as small steps, and the level it earned. */
    private fun levelRow(context: Context, theme: Theme, passage: FinishedPassage): View = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        addView(
            Label(context, theme, TextStyle.BODY_STRONG).apply { text = passage.address },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
        )
        addView(steps(context, theme, passage, big = false))
        addView(
            Label(context, theme, TextStyle.CAPTION_STRONG, theme.palette.accent).apply {
                text = resources.getString(R.string.finish_row_level, passage.maxLevel)
                gravity = Gravity.END
            },
            LinearLayout.LayoutParams(theme.dp(LEVEL_WIDTH), LinearLayout.LayoutParams.WRAP_CONTENT),
        )
    }

    /**
     * Runs [change] on the levels and moves their height from what it was to what [change] leaves,
     * on the move spring, so the passages below slide instead of jumping.
     */
    private fun settleLevels(change: () -> Unit) {
        val levels = levels ?: return change()
        val from = if (levels.visibility == View.GONE) 0 else levels.height
        levelsHeight?.stop()
        levelsHeight = null
        change()
        if (!levels.isLaidOut) {
            levels.layoutParams = levels.layoutParams.apply { height = LinearLayout.LayoutParams.WRAP_CONTENT }
            return
        }
        levels.measure(
            View.MeasureSpec.makeMeasureSpec(levels.width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
        )
        val to = if (levels.visibility == View.GONE) 0 else levels.measuredHeight
        if (from == to) return
        val shown = levels.visibility
        levels.visibility = View.VISIBLE
        val params = levels.layoutParams
        val height = AnimatedValue(clock, from.toFloat(), threshold = 0.5f) { value ->
            params.height = value.toInt()
            levels.layoutParams = params
        }
        levelsHeight = height
        height.animateTo(to.toFloat(), Motion.MOVE) {
            params.height = LinearLayout.LayoutParams.WRAP_CONTENT
            levels.layoutParams = params
            levels.visibility = shown
            levelsHeight = null
        }
    }

    /**
     * One trained passage: its address, its level as small steps and its minutes; when its rest
     * lengthened, when it comes next; a red line if worth repeating.
     */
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
        top.addView(steps(context, theme, passage, big = false))
        top.addView(
            Label(context, theme, TextStyle.CAPTION, p.textSecond).apply {
                text = resources.duration(passage.timeMs)
                gravity = Gravity.END
            },
            LinearLayout.LayoutParams(theme.dp(TIME_WIDTH), LinearLayout.LayoutParams.WRAP_CONTENT),
        )
        row.addView(top)
        passage.againInDays?.let { days ->
            row.addView(
                Label(context, theme, TextStyle.CAPTION, p.textSecond).apply {
                    text = resources.getQuantityString(R.plurals.finish_again_in, days, days)
                },
                spaced(theme, Metrics.SPACE_XS),
            )
        }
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

    /**
     * Five round steps: up to the passage's level filled, up to its highest earned ringed, the rest
     * empty; small dots in a row, or [big] ones with their numbers in a card.
     */
    private fun steps(context: Context, theme: Theme, passage: FinishedPassage, big: Boolean): View = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        contentDescription = resources.getString(R.string.passage_editor_level_step, passage.level)
        val side = if (big) BIG_STEP else STEP
        val size = theme.dp(side)
        val radius = side / 2f
        (1..PassageLevel.entries.size).forEach { step ->
            val filled = step <= passage.level
            addView(Label(context, theme, TextStyle.CAPTION_STRONG, if (filled) theme.palette.onAccent else theme.palette.textSecond).apply {
                gravity = Gravity.CENTER
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                if (big) text = step.toString()
                background = when {
                    filled -> theme.gradient(radius)
                    step <= passage.maxLevel -> theme.gradientOutline(radius)
                    else -> theme.rounded(theme.palette.emptyMark, radius)
                }
            }, LinearLayout.LayoutParams(size, size).apply {
                marginStart = if (big && step == 1) 0 else theme.dp(if (big) BIG_STEP_GAP else STEP_GAP)
            })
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

        /** The cup's side, in dp: big enough to anchor the eye, small enough to leave the content in sight. */
        private const val CUP_SIZE = 140
        private const val DECLINED = "declined"

        /** The heading's size, larger than a screen title's: the session is done. */
        private const val TITLE_SIZE = 32f

        /** The slipped words' size: scripture, but quieter than a passage read in full. */
        private const val SLIPPED_SIZE = 15f

        /** A level step's side and the room before it, in dp. */
        private const val STEP = 8
        private const val STEP_GAP = 3

        /** A step's side and the room between two in a level card, in dp. */
        private const val BIG_STEP = 26
        private const val BIG_STEP_GAP = 8

        /** The column of a time, in dp. */
        private const val TIME_WIDTH = 80

        /** The earned level's column in a card of several, in dp. */
        private const val LEVEL_WIDTH = 64

        /** How the row of one passage's choice shares its width: Train at level N gets more. */
        private const val NOT_YET_SHARE = 1f
        private const val TAKE_SHARE = 1.4f

        /** The session id saved in [state]; empty when there is none. */
        fun sessionId(state: Bundle): String = state.getString(SESSION_ID).orEmpty()

        /** Whether Not yet was chosen, as saved in [state]. */
        fun declined(state: Bundle): Boolean = state.getBoolean(DECLINED)
    }
}
