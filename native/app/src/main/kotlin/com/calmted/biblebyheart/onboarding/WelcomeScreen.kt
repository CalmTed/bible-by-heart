package com.calmted.biblebyheart.onboarding

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import com.calmted.biblebyheart.feedback.ReportButton
import com.calmted.biblebyheart.ui.Action
import com.calmted.biblebyheart.ui.art.Artwork
import com.calmted.biblebyheart.ui.art.ArtworkView
import com.calmted.biblebyheart.ui.art.Sword
import com.calmted.biblebyheart.ui.kit.Button
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/** One line of a welcome step: its [text] and the [icon] drawn in the accent color. */
class WelcomePoint(val text: Int, val icon: (Int) -> Artwork)

/**
 * One step of the welcome a person with no passages sees: a picture over at least a third of
 * the screen and whatever room the words leave, then an optional [title] and [intro], a [heading]
 * with its [points], and the ways on. The first action is the likely one and gets the filled
 * button. The bug in the picture's corner runs [report].
 */
class WelcomeScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    private val title: Int?,
    private val intro: Int?,
    private val heading: Int,
    private val points: List<WelcomePoint>,
    val actions: List<Action>,
    val report: () -> Unit,
) : Screen() {
    private var parts: List<View> = emptyList()

    override fun createView(context: Context): View {
        val theme = theme()
        val p = theme.palette
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            val edge = theme.dp(Metrics.SCREEN_EDGE)
            setPadding(edge, theme.dp(TOP), edge, theme.dp(Metrics.SPACE_XXXL))
        }
        val picture = FrameLayout(context).apply {
            background = theme.rounded(p.surface, Metrics.CORNER)
            minimumHeight = (context.resources.displayMetrics.heightPixels * PICTURE_SHARE).toInt() - theme.dp(TOP)
            addView(
                ReportButton(context, theme, clock, report),
                FrameLayout.LayoutParams(theme.dp(ReportButton.SIZE), theme.dp(ReportButton.SIZE), Gravity.TOP or Gravity.END),
            )
        }
        picture.addView(
            ArtworkView(context, Sword.of(false, p.accent), theme.dp(SWORD_HEIGHT)),
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER),
        )
        column.addView(picture, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        title?.let { column.addView(Label(context, theme, TextStyle.TITLE).apply { setText(it) }, spaced(theme, Metrics.SPACE_XXL)) }
        intro?.let {
            column.addView(Label(context, theme, TextStyle.BODY, p.textSecond).apply { setText(it) }, spaced(theme, Metrics.SPACE_S))
        }
        column.addView(
            Label(context, theme, TextStyle.OVERLINE, p.accent).apply { setText(heading) },
            spaced(theme, if (title == null) Metrics.SPACE_XXL else Metrics.SPACE_XL),
        )
        for (item in points) column.addView(point(context, theme, item), spaced(theme, Metrics.SPACE_M))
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
        return ScrollView(context).apply {
            setBackgroundColor(p.background)
            isFillViewport = true
            addView(column)
        }
    }

    override fun parts(): List<View> = parts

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

    private companion object {
        /** Below the status bar, as on the other screens. */
        const val TOP = 48
        const val ICON_SIZE = 24

        /** The sword's height in the picture; the picture keeps at least a third of the screen. */
        const val SWORD_HEIGHT = 120

        /** The least share of the screen's height the picture takes, so the words take at most the rest. */
        const val PICTURE_SHARE = 0.35f
    }
}
