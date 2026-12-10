package com.calmted.biblebyheart.onboarding

import android.content.Context
import android.view.Gravity
import android.view.View
import android.view.ViewTreeObserver
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Space
import com.calmted.biblebyheart.feedback.ReportButton
import com.calmted.biblebyheart.ui.Action
import com.calmted.biblebyheart.ui.art.Artwork
import com.calmted.biblebyheart.ui.art.ArtworkView
import com.calmted.biblebyheart.ui.art.Sword
import com.calmted.biblebyheart.ui.kit.BottomInset
import com.calmted.biblebyheart.ui.kit.Button
import com.calmted.biblebyheart.ui.kit.Entrance
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.kit.ScreenScroll
import com.calmted.biblebyheart.ui.kit.TopInset
import com.calmted.biblebyheart.ui.motion.AnimatedValue
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Motion
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/** One line of the welcome: its [text] and the [icon] drawn in the accent color. */
class WelcomePoint(val text: Int, val icon: (Int) -> Artwork)

/** A group of the welcome's lines under its [heading]. */
class WelcomeSection(val heading: Int, val points: List<WelcomePoint>)

/**
 * The welcome a person with no passages sees: the sword in color, on the screen's own
 * background, over at most [PICTURE_SHARE] of the screen's height, then an optional [title] and
 * [intro], the [sections], each a heading with its lines, and the ways on at the bottom. The first action is the
 * likely one and gets the filled button. The bug in the picture's corner runs [report].
 *
 * With [opening], the first time the screen shows, the sword starts in the middle of the screen,
 * where the starting window's icon stood, and settles into its place while the words and then the
 * buttons arrive one after another (see [Motion]).
 */
class WelcomeScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    private val opening: Boolean,
    private val title: Int?,
    private val intro: Int?,
    private val sections: List<WelcomeSection>,
    val actions: List<Action>,
    val report: () -> Unit,
) : Screen() {
    private var parts: List<View> = emptyList()

    /** Whether the opening has played, or is playing, so it plays once. */
    private var opened = !opening

    override fun createView(context: Context): View {
        val theme = theme()
        val p = theme.palette
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = !opening
            val edge = theme.dp(Metrics.SCREEN_EDGE)
            setPadding(edge, theme.dp(TopInset.GAP), edge, theme.dp(BottomInset.GAP))
        }
        val pictureHeight = (context.resources.displayMetrics.heightPixels * PICTURE_SHARE).toInt() - theme.dp(TopInset.GAP)
        val sword = ArtworkView(context, Sword.of(true, p.accent), pictureHeight)
        val bug = ReportButton(context, theme, clock, report)
        val picture = FrameLayout(context).apply {
            // The opening starts the sword in the middle of the screen, outside its own room.
            clipChildren = !opening
            addView(sword, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
            addView(
                bug,
                FrameLayout.LayoutParams(theme.dp(ReportButton.SIZE), theme.dp(ReportButton.SIZE), Gravity.TOP or Gravity.END),
            )
        }
        column.addView(picture, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, pictureHeight))
        title?.let { column.addView(Label(context, theme, TextStyle.TITLE).apply { setText(it) }, spaced(theme, Metrics.SPACE_XXL)) }
        intro?.let {
            column.addView(Label(context, theme, TextStyle.BODY, p.textSecond).apply { setText(it) }, spaced(theme, Metrics.SPACE_S))
        }
        sections.forEachIndexed { i, section ->
            column.addView(
                Label(context, theme, TextStyle.OVERLINE, p.accent).apply { setText(section.heading) },
                spaced(theme, if (i == 0 && title == null) Metrics.SPACE_XXL else Metrics.SPACE_XL),
            )
            for (item in section.points) column.addView(point(context, theme, item), spaced(theme, Metrics.SPACE_M))
        }
        // The room the words leave goes above the buttons, so they stay low, near the thumb.
        column.addView(Space(context), LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        actions.forEachIndexed { i, action ->
            val kind = if (i == 0) Button.Kind.PRIMARY else Button.Kind.SECONDARY
            column.addView(
                Button(context, theme, clock, kind).apply {
                    setText(action.label)
                    setOnClickListener { action.run() }
                },
                spaced(theme, if (i == 0) Metrics.SPACE_XXL else Metrics.SPACE_M),
            )
        }
        parts = (0 until column.childCount).map(column::getChildAt)
        val buttons = parts.takeLast(actions.size)
        val words = parts.drop(1).dropLast(actions.size + 1)
        if (!opened) {
            opened = true
            open(sword, words, buttons + bug, theme)
        }
        return ScreenScroll(context).apply {
            setBackgroundColor(p.background)
            isFillViewport = true
            addView(column)
            // The window reaches under the system bars from Android 15 on: the buttons stay above the
            // navigation bar, and the content scrolls out of sight at the status bar.
            BottomInset.scrollClear(this)
        }
    }

    override fun parts(): List<View> = parts

    /**
     * Plays the opening: [sword] from the middle of the screen to its place, then [words] and then
     * [buttons] arriving in turn. Everything but the sword is hidden until its turn.
     */
    private fun open(sword: View, words: List<View>, buttons: List<View>, theme: Theme) {
        (words + buttons).forEach { it.alpha = 0f }
        // How far below its place the sword starts, known once it is laid out.
        var from = 0f
        val place = { at: Float ->
            val scale = Motion.INTRO_START_SCALE + (1f - Motion.INTRO_START_SCALE) * at
            sword.scaleX = scale
            sword.scaleY = scale
            sword.translationY = (1f - at) * from
        }
        val settled = AnimatedValue(clock, 0f, threshold = 0.001f, onChange = place)
        sword.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                sword.viewTreeObserver.removeOnPreDrawListener(this)
                from = middleOffset(sword)
                place(0f)
                sword.postDelayed({ settled.animateTo(1f, Motion.GENTLE) }, Motion.INTRO_HOLD_MS)
                Entrance.inTurn(words, clock, theme, wordsAfter())
                Entrance.inTurn(buttons, clock, theme, buttonsAfter(words.size))
                return true
            }
        })
    }

    /** How far [sword] is above the middle of the screen, in pixels: where its opening starts. */
    private fun middleOffset(sword: View): Float {
        val at = IntArray(2)
        sword.getLocationInWindow(at)
        return sword.rootView.height / 2f - (at[1] - sword.translationY + sword.height / 2f)
    }

    /** One point: its icon, then its text beside it. */
    private fun point(context: Context, theme: Theme, item: WelcomePoint): View =
        LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(
                ArtworkView(context, item.icon(theme.palette.accent), theme.dp(ICON_SIZE)),
                LinearLayout.LayoutParams(theme.dp(ICON_SIZE), theme.dp(ICON_SIZE)).apply {
                    marginEnd = theme.dp(Metrics.SPACE_M)
                },
            )
            addView(
                Label(context, theme, TextStyle.BODY).apply { setText(item.text) },
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
            )
        }

    private fun spaced(theme: Theme, topDp: Int) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
    ).apply { topMargin = theme.dp(topDp) }

    companion object {
        private const val ICON_SIZE = 24

        /** When the opening's words start arriving, in milliseconds after the screen shows. */
        fun wordsAfter(): Long = Motion.INTRO_HOLD_MS + Motion.INTRO_WORDS_MS

        /** When the opening's buttons start arriving, after [words] parts of words, in milliseconds after the screen shows. */
        fun buttonsAfter(words: Int): Long = wordsAfter() + words * Motion.STEP_MS + Motion.INTRO_BUTTONS_GAP_MS

        /** The share of the screen's height the picture takes at most, counted from the top. */
        private const val PICTURE_SHARE = 0.4f
    }
}
