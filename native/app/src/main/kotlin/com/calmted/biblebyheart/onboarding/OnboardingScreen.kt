package com.calmted.biblebyheart.onboarding

import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.translations.ShippedTranslation
import com.calmted.biblebyheart.ui.kit.Button
import com.calmted.biblebyheart.ui.kit.Chip
import com.calmted.biblebyheart.ui.kit.ChipFlow
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * Where a new person chooses what to learn. The translation comes first, because a passage's
 * address and text depend on it: [translationId] starts as the one the phone's language
 * suggests, and every other of [translations] is in sight, a single tap away.
 */
class OnboardingScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    private val translations: List<ShippedTranslation>,
    translationId: String,
    val start: () -> Unit,
) : Screen() {
    /** The chosen translation's id. */
    var translationId: String = translationId
        private set

    private var parts: List<View> = emptyList()
    private var chips: Map<String, Chip> = emptyMap()

    /** Chooses the translation [id], one of [translations]. */
    fun choose(id: String) {
        if (translations.none { it.id == id }) return
        translationId = id
        chips.forEach { (chipId, chip) -> chip.isSelected = chipId == id }
    }

    override fun createView(context: Context): View {
        val theme = theme()
        val p = theme.palette
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            val edge = theme.dp(Metrics.SCREEN_EDGE)
            setPadding(edge, theme.dp(TOP), edge, theme.dp(Metrics.SPACE_XXXL))
        }
        column.addView(Label(context, theme, TextStyle.TITLE).apply { setText(R.string.onboarding_title) })
        column.addView(
            Label(context, theme, TextStyle.OVERLINE, p.accent).apply { setText(R.string.onboarding_translation) },
            spaced(theme, Metrics.SPACE_XXL),
        )
        val flow = ChipFlow(context, theme.dp(Metrics.SPACE_S))
        chips = translations.associate { translation ->
            translation.id to Chip(context, theme, clock).apply {
                text = translation.name
                isSelected = translation.id == translationId
                setOnClickListener { choose(translation.id) }
            }
        }
        chips.values.forEach(flow::addView)
        column.addView(flow, spaced(theme, Metrics.SPACE_M))
        column.addView(
            Label(context, theme, TextStyle.BODY, p.textSecond).apply { setText(R.string.placeholder_being_built) },
            spaced(theme, Metrics.SPACE_XXL),
        )
        column.addView(
            Button(context, theme, clock).apply {
                setText(R.string.onboarding_start)
                setOnClickListener { start() }
            },
            spaced(theme, Metrics.SPACE_XXL),
        )
        parts = (0 until column.childCount).map(column::getChildAt)
        return ScrollView(context).apply {
            setBackgroundColor(p.background)
            isFillViewport = true
            addView(column)
        }
    }

    override fun parts(): List<View> = parts

    override fun save(out: Bundle) {
        out.putString(TRANSLATION, translationId)
    }

    private fun spaced(theme: Theme, topDp: Int) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
    ).apply { topMargin = theme.dp(topDp) }

    companion object {
        /** Below the status bar, as on the other screens. */
        private const val TOP = 48
        private const val TRANSLATION = "translation"

        /** The translation [save] wrote, or null when it wrote none. */
        fun translationId(state: Bundle): String? = state.getString(TRANSLATION)
    }
}
