package com.calmted.biblebyheart.onboarding

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.ui.art.Artwork
import com.calmted.biblebyheart.ui.art.ArtworkView
import com.calmted.biblebyheart.ui.art.Icons
import com.calmted.biblebyheart.ui.art.SwordLogo
import com.calmted.biblebyheart.ui.kit.Button
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * The first screen of a person with no passages: a greeting, in short what the app is for and
 * what it is not, each point with its picture, then the two ways on. Choosing passages is the
 * likely one and gets the filled button.
 */
class WelcomeScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    val choosePassages: () -> Unit,
    val goHome: () -> Unit,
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
        column.addView(
            ArtworkView(context, SwordLogo.artwork, theme.dp(LOGO_HEIGHT)),
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { gravity = Gravity.CENTER_HORIZONTAL },
        )
        column.addView(Label(context, theme, TextStyle.TITLE).apply { setText(R.string.welcome_title) }, spaced(theme, Metrics.SPACE_S))
        column.addView(
            Label(context, theme, TextStyle.BODY, p.textSecond).apply { setText(R.string.welcome_greeting) },
            spaced(theme, Metrics.SPACE_S),
        )

        column.addView(heading(context, theme, R.string.welcome_for), spaced(theme, Metrics.SPACE_XXL))
        column.addView(point(context, theme, Icons.book(p.accent), R.string.welcome_for_text), spaced(theme, Metrics.SPACE_M))
        column.addView(point(context, theme, Icons.bookmark(p.accent), R.string.welcome_for_address), spaced(theme, Metrics.SPACE_M))
        column.addView(point(context, theme, Icons.calendar(p.accent), R.string.welcome_for_daily), spaced(theme, Metrics.SPACE_M))

        column.addView(heading(context, theme, R.string.welcome_not), spaced(theme, Metrics.SPACE_XXL))
        column.addView(point(context, theme, Icons.not(p.textSecond), R.string.welcome_not_game), spaced(theme, Metrics.SPACE_M))
        column.addView(point(context, theme, Icons.book(p.textSecond), R.string.welcome_not_reader), spaced(theme, Metrics.SPACE_M))
        column.addView(point(context, theme, Icons.phone(p.textSecond), R.string.welcome_not_online), spaced(theme, Metrics.SPACE_M))

        column.addView(
            Button(context, theme, clock, Button.Kind.PRIMARY).apply {
                setText(R.string.welcome_choose_passages)
                setOnClickListener { choosePassages() }
            },
            spaced(theme, Metrics.SPACE_XXXL),
        )
        column.addView(
            Button(context, theme, clock, Button.Kind.SECONDARY).apply {
                setText(R.string.welcome_go_home)
                setOnClickListener { goHome() }
            },
            spaced(theme, Metrics.SPACE_M),
        )
        parts = (0 until column.childCount).map(column::getChildAt)
        return ScrollView(context).apply {
            setBackgroundColor(p.background)
            isFillViewport = true
            addView(column)
        }
    }

    override fun parts(): List<View> = parts

    private fun heading(context: Context, theme: Theme, text: Int) =
        Label(context, theme, TextStyle.OVERLINE, theme.palette.accent).apply { setText(text) }

    /** One point: its picture, then its text beside it. */
    private fun point(context: Context, theme: Theme, icon: Artwork, text: Int): View =
        LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(
                ArtworkView(context, icon, theme.dp(ICON_SIZE)),
                LinearLayout.LayoutParams(theme.dp(ICON_SIZE), theme.dp(ICON_SIZE)).apply {
                    marginEnd = theme.dp(Metrics.SPACE_M)
                },
            )
            addView(
                Label(context, theme, TextStyle.BODY).apply { setText(text) },
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
            )
        }

    private fun spaced(theme: Theme, topDp: Int) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
    ).apply { topMargin = theme.dp(topDp) }

    private companion object {
        /** Below the status bar, as on the other screens. */
        const val TOP = 48
        const val LOGO_HEIGHT = 120
        const val ICON_SIZE = 28
    }
}
