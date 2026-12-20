package com.calmted.biblebyheart.home

import android.content.Context
import android.util.Log
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Space
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.data.WeeklyMetric
import com.calmted.biblebyheart.feedback.ReportButton
import com.calmted.biblebyheart.stats.DaysInARow
import com.calmted.biblebyheart.stats.Milestone
import com.calmted.biblebyheart.stats.MilestoneText
import com.calmted.biblebyheart.ui.AppLanguage
import com.calmted.biblebyheart.ui.art.SettingsIcon
import com.calmted.biblebyheart.ui.art.TapArtworkView
import com.calmted.biblebyheart.ui.kit.BottomInset
import com.calmted.biblebyheart.ui.kit.Confetti
import com.calmted.biblebyheart.ui.kit.DayFollower
import com.calmted.biblebyheart.ui.kit.HappyVibration
import com.calmted.biblebyheart.ui.kit.IconButton
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.kit.SystemBars
import com.calmted.biblebyheart.ui.kit.TapTick
import com.calmted.biblebyheart.ui.kit.TopInset
import com.calmted.biblebyheart.ui.motion.AnimatedValue
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Motion
import com.calmted.biblebyheart.ui.theme.SeasonDay
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme
import java.time.LocalDate

/**
 * Home: the picture (see [HomePicture]), in color once today is trained and only its outline
 * before, the app's name and the days trained in a row under it; settings and the bug at the top; the toolbar at the
 * bottom (see [HomeToolbar]). The days trained fill the room between the name and the toolbar, in
 * the form that fits how much the person trains (see [DaysChart]), with a summary line under them
 * once any of them is trained. On a day a
 * milestone is reached, a celebration block naming it stands in place of that line; a tap on it
 * bursts confetti with a happy vibration, as often as it is tapped.
 *
 * [loadSummary] hands over what it shows, on the main thread; it is asked each time home comes
 * into sight, so a session just finished shows at once, and when a new day begins (see
 * [DayFollower]). Train runs [train], or [addPassages]
 * when there are no passages to train. With more than one train mode turned on, Train first
 * grows into a sheet of them (see [TrainModeSheet]) and runs [train] with the chosen mode's id;
 * otherwise it runs [train] with null, for the active mode. Passages runs [passages], Stats
 * [stats], the sliders [settings] and the bug [report]. A tap on a trained day runs [openDay]
 * with that day. Fedir's messages show under the top row, in [language] (see [HomeMessagesView]),
 * from [loadMessages]; a closed one is kept by [closeMessage].
 */
class HomeScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    private val loadSummary: (onLoaded: (Result<HomeSummary>) -> Unit) -> Unit,
    private val language: AppLanguage,
    private val loadMessages: (onLoaded: (KeptMessages) -> Unit) -> Unit,
    private val closeMessage: (id: String) -> Unit,
    val train: (trainModeId: String?) -> Unit,
    val addPassages: () -> Unit,
    val passages: () -> Unit,
    val stats: () -> Unit,
    val openDay: (LocalDate) -> Unit,
    val settings: () -> Unit,
    val report: () -> Unit,
) : Screen() {
    private var parts: List<View> = emptyList()

    /** What home shows; null until it is first loaded. */
    var summary: HomeSummary? = null
        private set

    /** Counts the loads asked for, so only the newest one's answer is shown. */
    private var loads = 0

    private var builtTheme: Theme? = null
    private var picture: FrameLayout? = null
    private var days: Label? = null
    private var chart: DaysChart? = null
    private var daysLine: Label? = null
    private var celebration: CelebrationLabel? = null
    private var confetti: Confetti? = null
    private var toolbar: HomeToolbar? = null
    private var root: FrameLayout? = null
    private var modeSheet: TrainModeSheet? = null

    /** Home opened before its picture was there: the picture settles in as it shows. */
    private var settlesIn = false

    /** The picture's size while it settles in, 1 at rest. */
    private val pictureScale = AnimatedValue(clock, 1f, threshold = 0.001f) { scale ->
        picture?.scaleX = scale
        picture?.scaleY = scale
    }

    /** The picture on screen, and whether it is the trained-today one. */
    private var pictureKind: HomePicture.Kind? = null
    private var pictureTrained = false

    /**
     * Starts training, asking first which train mode when there is more than one, or opens the
     * passages to add some when there is nothing to train.
     */
    fun trainOrAdd() {
        val summary = summary
        when {
            summary?.hasPassages == false -> addPassages()
            summary?.choosesTrainMode == true -> showTrainModes(summary)
            else -> train(null)
        }
    }

    /** Starts training with the train mode [id]. */
    fun chooseTrainMode(id: String) = train(id)

    /** Grows the Train button into the sheet of train modes; one sheet at a time. */
    private fun showTrainModes(summary: HomeSummary) {
        val root = root ?: return
        val toolbar = toolbar ?: return
        val theme = builtTheme ?: return
        if (modeSheet?.let { it.isAttachedToWindow && !it.isClosing } == true) return
        val bottom = (toolbar.layoutParams as? FrameLayout.LayoutParams)?.bottomMargin ?: 0
        modeSheet = TrainModeSheet(
            root.context, theme, clock, summary.trainModes, summary.activeTrainModeId, toolbar.trainButton, ::chooseTrainMode,
        ).also { it.showIn(root, theme.dp(Metrics.SPACE_L), bottom) }
    }

    /** Shows [summary]: the picture's look, the days in a row, and what Train does. */
    fun show(summary: HomeSummary) {
        this.summary = summary
        showPicture(summary.streak.today)
        days?.let { line ->
            line.text = DaysInARow.text(line.resources, summary.streak.days)
            line.visibility = View.VISIBLE
        }
        toolbar?.showTrain(summary.hasPassages)
        summary.days?.let(::showDays)
        showMilestone(summary.milestone)
    }

    /** Puts the block celebrating [milestone] in place of the days' summary line; null brings the line back. */
    private fun showMilestone(milestone: Milestone?) {
        val block = celebration ?: return
        val line = daysLine ?: return
        if (milestone == null) {
            block.visibility = View.GONE
            line.visibility = if (line.text.isNullOrEmpty()) View.INVISIBLE else View.VISIBLE
            return
        }
        block.text = MilestoneText.celebration(block.resources, milestone)
        block.visibility = View.VISIBLE
        line.visibility = View.GONE
    }

    /** Bursts confetti from the celebration block, with a happy vibration when the person lets the app vibrate. */
    fun celebrate() {
        val block = celebration ?: return
        val confetti = confetti ?: return
        confetti.burstFrom(block, block.touch)
        if (summary?.haptics != false) HappyVibration.play(block.context)
    }

    /** Shows [days] and their summary line, which keeps its room while there is nothing to sum up. */
    private fun showDays(days: HomeDays) {
        chart?.let { chart ->
            chart.show(days, summary?.haptics != false)
            chart.visibility = View.VISIBLE
        }
        daysLine?.let { line ->
            val text = daysSummary(line, days)
            line.text = text
            line.visibility = if (text == null) View.INVISIBLE else View.VISIBLE
        }
    }

    /**
     * What [days] add up to and how many were trained; null before any of them is.
     */
    private fun daysSummary(view: View, days: HomeDays): String? {
        if (days.daysTrained == 0) return null
        val resources = view.resources
        val totals = when (days.metric) {
            WeeklyMetric.VERSES -> R.plurals.home_week_verses
            WeeklyMetric.MINUTES -> R.plurals.home_week_minutes
            WeeklyMetric.SESSIONS -> R.plurals.home_week_sessions
        }
        val total = resources.getQuantityString(totals, days.total, days.total)
        val trained = resources.getQuantityString(R.plurals.home_week_days, days.daysTrained, days.daysTrained)
        return resources.getString(R.string.home_week_summary, total, trained)
    }

    /**
     * Draws today's picture in color when [trainedToday], else its outline. Its paths are long, so
     * the picture is built again only when it or its look changes.
     */
    private fun showPicture(trainedToday: Boolean) {
        val theme = builtTheme ?: return
        val holder = picture ?: return
        val kind = HomePicture.kind(SeasonDay.get())
        if (holder.childCount == 0 || pictureKind != kind || pictureTrained != trainedToday) {
            holder.removeAllViews()
            val effect = HomePicture.tapEffect(kind, trainedToday, theme.palette.text)
            val tapped = TapArtworkView(holder.context, clock, effect) {
                if (summary?.haptics != false) TapTick.play(holder.context)
            }
            holder.addView(tapped, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
            pictureKind = kind
            pictureTrained = trainedToday
        }
        holder.visibility = View.VISIBLE
        if (settlesIn) settleIn()
    }

    /** The toolbar rises, the picture settles and the days trained grow in. */
    override fun opened() {
        toolbar?.riseIn()
        chart?.growIn()
        if (picture?.visibility == View.VISIBLE) settleIn() else settlesIn = true
    }

    /** Lets the picture settle from a little larger to its size. */
    private fun settleIn() {
        settlesIn = false
        pictureScale.snapTo(Motion.PICTURE_START_SCALE)
        pictureScale.animateTo(1f, Motion.GENTLE)
    }

    override fun createView(context: Context): View {
        val theme = theme()
        builtTheme = theme
        val edge = theme.dp(Metrics.SCREEN_EDGE)

        val picture = FrameLayout(context).apply { visibility = View.INVISIBLE }
        this.picture = picture
        val root = object : FrameLayout(context) {
            override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
                // The picture is a share of the screen, so it is a picture on a small phone and
                // not a stamp on a tablet; its size follows the screen's, before anything is measured.
                var height = logoHeight(
                    MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.getSize(heightMeasureSpec), theme.dp(1f),
                )
                sizePicture(height)
                super.onMeasure(widthMeasureSpec, heightMeasureSpec)
                // On a short screen the picture gives up room first, so the days trained still fit
                // above the toolbar. The room it frees is shared with the space above it, so the
                // measure is repeated a few times.
                val chart = chart ?: return
                repeat(SHRINK_TRIES) {
                    val shrunk = shrunkLogo(height, chart.measuredHeight, chart.leastHeight, theme.dp(LOGO_GONE).toInt())
                    if (shrunk == height) return
                    height = shrunk
                    sizePicture(height)
                    super.onMeasure(widthMeasureSpec, heightMeasureSpec)
                }
            }

            /** Gives the picture [height] for the next measure. */
            private fun sizePicture(height: Int) {
                picture.layoutParams.height = height
                picture.layoutParams.width = (height * HomePicture.RATIO).toInt()
                // A view asked for a size it was measured at before answers from its cache and
                // leaves its children as they were: the chart is read right after, so the picture
                // and the chart, and the views around them, are measured afresh.
                chart?.let(::measureAfresh)
                measureAfresh(picture)
            }

            private fun measureAfresh(view: View) {
                var next: View? = view
                while (next != null && next !== this) {
                    next.forceLayout()
                    next = next.parent as? View
                }
            }
        }
        root.setBackgroundColor(theme.palette.background)
        this.root = root

        // The picture settling from a little larger draws past its own room.
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
        }
        root.addView(column, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        val sliders = IconButton(context, theme, clock, SettingsIcon.of(theme.palette.textSecond), R.string.home_settings, settings)
        val top = ReportButton.titleRow(context, theme, clock, Space(context), report, listOf(sliders))
        column.addView(top, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            marginStart = edge
            marginEnd = edge
        })
        val messages = HomeMessagesView(context, theme, clock, language, loadMessages, closeMessage)
        column.addView(messages, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            marginStart = edge
            marginEnd = edge
            topMargin = theme.dp(Metrics.SPACE_S)
        })
        column.addView(Space(context), LinearLayout.LayoutParams(0, 0, ABOVE))

        val name = Label(context, theme, TextStyle.DISPLAY).apply {
            setText(R.string.app_name)
            gravity = Gravity.CENTER
        }
        val days = Label(context, theme, TextStyle.BODY, theme.palette.textSecond).apply {
            gravity = Gravity.CENTER
            visibility = View.INVISIBLE
        }
        this.days = days
        val block = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            gravity = Gravity.CENTER_HORIZONTAL
            addView(picture, LinearLayout.LayoutParams(0, 0))
            addView(name, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = theme.dp(Metrics.SPACE_S)
            })
            addView(days, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = theme.dp(Metrics.SPACE_XS)
            })
        }
        column.addView(block, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            marginStart = edge
            marginEnd = edge
        })
        val chart = DaysChart(context, theme, clock) { day -> openDay(day.date) }.apply { visibility = View.INVISIBLE }
        this.chart = chart
        val line = Label(context, theme, TextStyle.CAPTION, theme.palette.textSecond).apply {
            gravity = Gravity.CENTER
            visibility = View.INVISIBLE
        }
        this.daysLine = line
        val celebration = CelebrationLabel(context, theme, clock).apply {
            visibility = View.GONE
            setOnClickListener { celebrate() }
        }
        this.celebration = celebration
        val trained = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(chart, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
            addView(line, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = theme.dp(Metrics.SPACE_S)
            })
            addView(celebration, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = theme.dp(Metrics.SPACE_M)
            })
        }
        column.addView(trained, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, BELOW).apply {
            marginStart = edge
            marginEnd = edge
            topMargin = theme.dp(Metrics.SPACE_XXL)
            bottomMargin = theme.dp(Metrics.SPACE_L)
        })

        val toolbar = HomeToolbar(context, theme, clock, passages, ::trainOrAdd, stats)
        this.toolbar = toolbar
        val side = theme.dp(Metrics.SPACE_L)
        val toolbarParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, theme.dp(HomeToolbar.HEIGHT), Gravity.BOTTOM).apply {
            leftMargin = side
            rightMargin = side
        }
        root.addView(toolbar, toolbarParams)
        val confetti = Confetti(context, theme, clock)
        this.confetti = confetti
        root.addView(confetti, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        // The window reaches under the system bars from Android 15 on: the toolbar sits above the navigation bar.
        SystemBars.follow(root) { top, bar, _ ->
            toolbarParams.bottomMargin = theme.dp(BottomInset.GAP) + bar
            toolbar.layoutParams = toolbarParams
            column.setPadding(0, top + theme.dp(TopInset.GAP), 0, toolbarParams.bottomMargin + theme.dp(HomeToolbar.HEIGHT))
        }
        root.addView(DayFollower(context, ::load), FrameLayout.LayoutParams(0, 0))
        root.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) = load()

            override fun onViewDetachedFromWindow(view: View) {}
        })

        parts = listOf(top, messages, block, trained, toolbar)
        summary?.let(::show)
        return root
    }

    override fun parts(): List<View> = parts

    private fun load() {
        val load = ++loads
        loadSummary { loaded ->
            if (load != loads) return@loadSummary
            loaded.onSuccess(::show).onFailure { error ->
                Log.w(LOG_TAG, "Home summary not loaded", error)
                // Home is never left without its picture: the outline until a load succeeds.
                if (summary == null) showPicture(trainedToday = false)
            }
        }
    }

    companion object {
        private const val LOG_TAG = "Home"

        /** The room left over goes a quarter above the picture and the rest to the days trained below it. */
        private const val ABOVE = 1f
        private const val BELOW = 3f

        /** The picture's share of the screen's height. */
        private const val LOGO_SHARE = 0.2f

        /** The smallest the picture gets, in dp, so on a short phone it is still a picture. */
        private const val LOGO_MIN = 96f

        /** The widest the column around the picture gets, in dp, as on an unfolded foldable. */
        private const val CONTENT_MAX = 560f

        /** At least this much room beside the picture, in dp. */
        private const val LOGO_SIDE = 20f

        /**
         * The picture's height on a screen of [width] by [height] pixels at [density] pixels per
         * dp: a fifth of the height, narrower than the column it stands in, never under [LOGO_MIN].
         */
        fun logoHeight(width: Int, height: Int, density: Float): Int {
            val byWidth = (minOf(width.toFloat(), CONTENT_MAX * density) - LOGO_SIDE * 2 * density) / HomePicture.RATIO
            return maxOf(LOGO_MIN * density, minOf(height * LOGO_SHARE, byWidth)).toInt()
        }

        /** Below this height, in dp, the picture would be a stamp: it is left out instead. */
        private const val LOGO_GONE = 48f

        /** How many times the picture is shrunk and the screen measured again, at most. */
        private const val SHRINK_TRIES = 4

        /**
         * The picture's height when the days trained measured [chart] pixels and need [least]: the
         * picture [logo] high gives up what they lack, and is left out (0) once under [gone].
         */
        fun shrunkLogo(logo: Int, chart: Int, least: Int, gone: Int): Int {
            if (chart >= least || logo == 0) return logo
            val shrunk = logo - (least - chart)
            return if (shrunk < gone) 0 else shrunk
        }
    }
}
