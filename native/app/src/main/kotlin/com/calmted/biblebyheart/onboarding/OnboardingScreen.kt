package com.calmted.biblebyheart.onboarding

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.feedback.ReportButton
import com.calmted.biblebyheart.suggestions.SuggestedPassage
import com.calmted.biblebyheart.suggestions.SuggestionData
import com.calmted.biblebyheart.translations.ShippedTranslation
import com.calmted.biblebyheart.translations.TextRequests
import com.calmted.biblebyheart.ui.kit.Button
import com.calmted.biblebyheart.ui.kit.Chip
import com.calmted.biblebyheart.ui.kit.ChipFlow
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.motion.AnimatedValue
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Motion
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme
import java.lang.ref.WeakReference

/**
 * Where a new person chooses what to learn. The translation comes first, because a passage's
 * address and text depend on it: [translationId] starts as the one the phone's language
 * suggests, and every other of [translations] is in sight, a single tap away.
 *
 * Under it are suggested passages to tap, from the bundled data [loadSuggestions] hands over
 * (see [PassagePicker]); more come into sight on request. The start button rises from the bottom,
 * in reach of the thumb, once a passage is chosen. Tapping it hands the chosen passages, with
 * the text the picker has for them, to [save]; once they are saved, [start] goes on. A passage
 * whose text is not bundled in the translation shows its address alone until [texts] brings the
 * text, which may be only once the phone is online. [shownIds] and [chosenIds] restore the
 * picker as it was left. The bug beside the title runs [report].
 */
class OnboardingScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    private val translations: List<ShippedTranslation>,
    translationId: String,
    private val loadSuggestions: (onLoaded: (Result<SuggestionData>) -> Unit) -> Unit,
    private val texts: TextRequests,
    private val save: (translationId: String, chosen: List<ChosenPassage>, onSaved: (Result<Unit>) -> Unit) -> Unit,
    val start: () -> Unit,
    val report: () -> Unit,
    private val shownIds: List<String> = emptyList(),
    private val chosenIds: List<String> = emptyList(),
) : Screen() {
    /** The chosen translation's id. */
    var translationId: String = translationId
        private set

    private var parts: List<View> = emptyList()
    private var chips: Map<String, Chip> = emptyMap()

    private var data: SuggestionData? = null
    private var picker: PassagePicker? = null
    private var cards: LinearLayout? = null
    private var more: Button? = null
    private var startButton: Button? = null
    private var startShown: AnimatedValue? = null

    /** The chosen passages are being saved: the start button waits, so they are saved once. */
    private var saving = false

    /** The waits for the text of the cards in sight, let go when the cards are replaced. */
    private val waits = mutableListOf<TextRequests.Waiting>()

    /** Chooses the translation [id], one of [translations]. */
    fun choose(id: String) {
        val translation = translations.firstOrNull { it.id == id } ?: return
        translationId = id
        chips.forEach { (chipId, chip) -> chip.isSelected = chipId == id }
        val picker = picker ?: return
        picker.switchTo(translation)
        showPassages(picker.shown, replace = true)
    }

    override fun createView(context: Context): View {
        val theme = theme()
        val p = theme.palette
        val edge = theme.dp(Metrics.SCREEN_EDGE)
        val startRoom = theme.dp(Metrics.BUTTON_HEIGHT + 2 * Metrics.SCREEN_EDGE)
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(edge, theme.dp(TOP), edge, startRoom)
        }
        val title = Label(context, theme, TextStyle.TITLE).apply { setText(R.string.onboarding_title) }
        column.addView(ReportButton.titleRow(context, theme, clock, title, report))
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
            Label(context, theme, TextStyle.OVERLINE, p.accent).apply { setText(R.string.onboarding_passages) },
            spaced(theme, Metrics.SPACE_XXL),
        )
        column.addView(
            Label(context, theme, TextStyle.BODY, p.textSecond).apply { setText(R.string.onboarding_passages_hint) },
            spaced(theme, Metrics.SPACE_XS),
        )
        val cards = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        this.cards = cards
        column.addView(cards, spaced(theme, Metrics.SPACE_XS))
        val more = Button(context, theme, clock, Button.Kind.SECONDARY).apply {
            setText(R.string.onboarding_more)
            visibility = View.GONE
            setOnClickListener { picker?.let { showPassages(it.showMore(), replace = false) } }
        }
        this.more = more
        column.addView(more, spaced(theme, Metrics.SPACE_L))
        parts = (0 until column.childCount).map(column::getChildAt)

        val startButton = Button(context, theme, clock).apply {
            setText(R.string.onboarding_start)
            isEnabled = false
            visibility = View.INVISIBLE
            setOnClickListener { saveChosen() }
        }
        this.startButton = startButton
        val startParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM,
        ).apply { setMargins(edge, 0, edge, edge) }
        val root = FrameLayout(context).apply {
            setBackgroundColor(p.background)
            addView(ScrollView(context).apply {
                // An id lets the platform keep the scroll position when the screen is built again.
                id = SCROLL
                isFillViewport = true
                addView(column)
            })
            addView(startButton, startParams)
        }
        // The window reaches under the navigation bar from Android 15 on: the button sits above it.
        root.setOnApplyWindowInsetsListener { _, insets ->
            val bar = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                insets.getInsets(WindowInsets.Type.navigationBars()).bottom
            } else {
                0
            }
            startParams.bottomMargin = edge + bar
            startButton.layoutParams = startParams
            column.setPadding(edge, theme.dp(TOP), edge, startRoom + bar)
            insets
        }
        // The navigator adds the screen after the window handed out its insets: ask for them again.
        root.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) = view.requestApplyInsets()
            override fun onViewDetachedFromWindow(view: View) {}
        })
        // Down is the button's height and margins below the screen's edge, and out of the way of touches.
        startShown = AnimatedValue(clock, 0f, threshold = 0.001f) { shown ->
            val hidden = startButton.height + startParams.bottomMargin + edge
            startButton.translationY = (1f - shown) * (if (hidden > edge) hidden else startRoom)
            startButton.visibility = if (shown > 0f) View.VISIBLE else View.INVISIBLE
        }

        loadSuggestions { loaded -> loaded.fold(::showSuggestions) { showMissing(context, theme, it) } }
        return root
    }

    private fun showSuggestions(data: SuggestionData) {
        val translation = translations.firstOrNull { it.id == translationId } ?: return
        this.data = data
        val picker = PassagePicker(data.suggestions, translation, shownIds, chosenIds)
        this.picker = picker
        showPassages(picker.shown, replace = true)
    }

    /** The bundled suggestions could not be read: a calm line in their place, and nothing to choose. */
    private fun showMissing(context: Context, theme: Theme, error: Throwable) {
        Log.e(LOG_TAG, "Suggestions could not be read", error)
        cards?.addView(Label(context, theme, TextStyle.BODY, theme.palette.textSecond).apply {
            setText(R.string.onboarding_suggestions_missing)
        })
    }

    /**
     * Puts cards for [passages] in sight: in place of all the cards when [replace], otherwise
     * under them. New cards rise in on the move spring, each from a little further down than the
     * one above, so they arrive one after another.
     */
    private fun showPassages(passages: List<SuggestedPassage>, replace: Boolean) {
        val cards = cards ?: return
        val data = data ?: return
        val picker = picker ?: return
        val theme = theme()
        val translation = picker.translation
        if (replace) {
            cards.removeAllViews()
            waits.forEach { it.cancel() }
            waits.clear()
        }
        val rise = theme.dp(Metrics.SPACE_XXL).toFloat()
        passages.forEachIndexed { i, passage ->
            val address = passage.addressIn(translation.id)
            val text = data.texts.text(translation.id, passage) ?: address?.let { texts.text(translation.id, it) }
            val card = SuggestionCard(cards.context, theme, clock, address?.format(translation.language).orEmpty(), text).apply {
                isSelected = picker.isChosen(passage)
                setOnClickListener {
                    isSelected = picker.toggle(passage)
                    followChoices()
                }
            }
            if (text == null && address != null) {
                // The wait outlives the screen when no text comes: it holds the card only weakly.
                val held = WeakReference(card)
                texts.ask(translation.id, address) { held.get()?.showText(it) }?.let(waits::add)
            }
            cards.addView(card, spaced(theme, Metrics.SPACE_M))
            val from = rise * (i + 1)
            card.alpha = 0f
            AnimatedValue(clock, 0f, threshold = 0.001f) { arrived ->
                card.translationY = (1f - arrived) * from
                card.alpha = arrived.coerceIn(0f, 1f)
            }.animateTo(1f, Motion.MOVE)
        }
        more?.visibility = if (picker.hasMore) View.VISIBLE else View.GONE
        followChoices()
    }

    /**
     * Saves the chosen passages, then starts. A save that fails leaves the choices as they are,
     * says so in a short note, and the button can be tapped again.
     */
    private fun saveChosen() {
        val picker = picker ?: return
        val data = data ?: return
        if (saving) return
        val translationId = picker.translation.id
        val chosen = picker.chosen.mapNotNull { passage ->
            val address = passage.addressIn(translationId) ?: return@mapNotNull null
            ChosenPassage(address, data.texts.text(translationId, passage) ?: texts.text(translationId, address))
        }
        if (chosen.isEmpty()) return
        saving = true
        startButton?.isEnabled = false
        save(translationId, chosen) { saved ->
            saving = false
            saved.fold(
                onSuccess = { start() },
                onFailure = { error ->
                    Log.e(LOG_TAG, "Chosen passages not saved", error)
                    startButton?.let { Toast.makeText(it.context, R.string.onboarding_not_saved, Toast.LENGTH_LONG).show() }
                    followChoices()
                },
            )
        }
    }

    /** The start button is up while some passage is chosen, and down while none is. */
    private fun followChoices() {
        val anyChosen = picker?.chosen?.isNotEmpty() == true
        startButton?.isEnabled = anyChosen && !saving
        startShown?.animateTo(if (anyChosen) 1f else 0f, Motion.MOVE)
    }

    override fun parts(): List<View> = parts

    override fun save(out: Bundle) {
        out.putString(TRANSLATION, translationId)
        val picker = picker
        out.putStringArrayList(SHOWN, ArrayList(picker?.shown?.map { it.id } ?: shownIds))
        out.putStringArrayList(CHOSEN, ArrayList(picker?.chosen?.map { it.id } ?: chosenIds))
    }

    private fun spaced(theme: Theme, topDp: Int) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
    ).apply { topMargin = theme.dp(topDp) }

    companion object {
        /** Below the status bar, as on the other screens. */
        private const val TOP = 48
        private const val TRANSLATION = "translation"
        private const val SHOWN = "shown"
        private const val CHOSEN = "chosen"
        private const val LOG_TAG = "Onboarding"
        private const val SCROLL = 1

        /** The translation [save] wrote, or null when it wrote none. */
        fun translationId(state: Bundle): String? = state.getString(TRANSLATION)

        /** The passages [save] wrote as in sight, top to bottom. */
        fun shownIds(state: Bundle): List<String> = state.getStringArrayList(SHOWN).orEmpty()

        /** The passages [save] wrote as chosen, in the order they were chosen. */
        fun chosenIds(state: Bundle): List<String> = state.getStringArrayList(CHOSEN).orEmpty()
    }
}
