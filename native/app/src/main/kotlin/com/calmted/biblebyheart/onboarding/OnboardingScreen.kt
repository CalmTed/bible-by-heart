package com.calmted.biblebyheart.onboarding

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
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
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.kit.PageSwitch
import com.calmted.biblebyheart.ui.kit.Pages
import com.calmted.biblebyheart.ui.motion.AnimatedValue
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Motion
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme
import java.lang.ref.WeakReference
import kotlin.math.abs

/**
 * Where a new person chooses what to learn. The translation comes first, because a passage's
 * address and text depend on it: [translationId] starts as the one the phone's language
 * suggests, and every other of [translations] is in a row under the title, a single tap away.
 *
 * Under it the suggested passages, from the bundled data [loadSuggestions] hands over (see
 * [PassagePicker]), lie on three pages side by side, swiped between or picked with the switch
 * above them: For you, the recommendations, more of them on request; Topics, each with its most
 * learned passages; All, in Bible order. A passage chosen on one page is chosen on every page.
 *
 * The start button rises from the bottom, in reach of the thumb, once a passage is chosen, and
 * says how many are. Tapping it hands the chosen passages, with the text the picker has for them,
 * to [save]; once they are saved, [start] goes on. A passage whose text is not bundled in the
 * translation shows its address alone until [texts] brings the text, asked for once its card
 * comes near sight, and which may come only once the phone is online. [shownIds], [chosenIds] and
 * [page] restore the picker as it was left. The bug beside the title runs [report].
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
    private val page: Int = FOR_YOU,
) : Screen() {
    /** The chosen translation's id. */
    var translationId: String = translationId
        private set

    private var parts: List<View> = emptyList()
    private var chips: Map<String, Chip> = emptyMap()

    private var data: SuggestionData? = null
    private var picker: PassagePicker? = null
    private var pages: Pages? = null
    private var root: View? = null

    /** The columns of the three pages, and the scrolling views around them, in page order. */
    private var columns: List<LinearLayout> = emptyList()
    private var scrolls: List<ScrollView> = emptyList()
    private var more: Button? = null
    private var startButton: Button? = null
    private var startShown: AnimatedValue? = null

    /** Every card in sight on any page, by passage id: a passage has a card on more than one page. */
    private val cards = HashMap<String, MutableList<SuggestionCard>>()

    /** Cards still without text, asked for once they come near sight. */
    private val textless = mutableListOf<Textless>()

    private class Textless(val page: Int, val card: SuggestionCard, val ask: () -> TextRequests.Waiting?)

    /** The waits for the text of the cards in sight, let go when the cards are replaced. */
    private val waits = mutableListOf<TextRequests.Waiting>()

    /**
     * The cards and headings of Topics and All still to build, a few a frame so building them never
     * stalls a frame; [building] runs while the screen is in the window.
     */
    private val steps = ArrayDeque<() -> Unit>()
    private val building = FrameClock.Listener {
        repeat(STEPS_PER_FRAME) { steps.removeFirstOrNull()?.invoke() }
        if (steps.isEmpty()) stopBuilding()
    }
    private var buildingAdded = false

    /** The chosen passages are being saved: the start button waits, so they are saved once. */
    private var saving = false

    /** Chooses the translation [id], one of [translations]. */
    fun choose(id: String) {
        val translation = translations.firstOrNull { it.id == id } ?: return
        translationId = id
        chips.forEach { (chipId, chip) -> chip.isSelected = chipId == id }
        val picker = picker ?: return
        picker.switchTo(translation)
        layOut()
    }

    override fun createView(context: Context): View {
        val theme = theme()
        val edge = theme.dp(Metrics.SCREEN_EDGE)
        val startRoom = theme.dp(Metrics.BUTTON_HEIGHT + 2 * Metrics.SCREEN_EDGE)
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, theme.dp(TOP), 0, 0)
        }
        val title = Label(context, theme, TextStyle.TITLE).apply { setText(R.string.onboarding_title) }
        column.addView(ReportButton.titleRow(context, theme, clock, title, report), edged(theme, 0))
        column.addView(translationRow(context, theme), LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { topMargin = theme.dp(Metrics.SPACE_L) })

        val pages = Pages(context, clock, page.coerceIn(FOR_YOU, ALL))
        this.pages = pages
        val names = listOf(R.string.onboarding_for_you, R.string.onboarding_topics, R.string.onboarding_all)
        val switch = PageSwitch(context, theme, names.map(context::getText), pages)
        column.addView(switch, edged(theme, Metrics.SPACE_L))
        column.addView(pages, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply {
            topMargin = theme.dp(Metrics.SPACE_S)
        })
        parts = (0 until column.childCount).map(column::getChildAt)

        columns = List(PAGES) {
            LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(edge, 0, edge, startRoom)
                // Text that has arrived is shown at once, adding to the card: never during a layout pass.
                addOnLayoutChangeListener { view, _, _, _, _, _, _, _, _ -> view.post(::askInSight) }
            }
        }
        scrolls = columns.mapIndexed { i, pageColumn ->
            ScrollView(context).apply {
                // An id lets the platform keep the scroll position when the screen is built again.
                id = SCROLL + i
                isFillViewport = true
                setOnScrollChangeListener { _, _, _, _, _ -> askInSight() }
                addView(pageColumn)
            }
        }
        scrolls.forEach(pages::addPage)
        pages.onMove = { position ->
            switch.follow(position)
            askInSight()
        }

        columns[FOR_YOU].addView(Label(context, theme, TextStyle.BODY, theme.palette.textSecond).apply {
            setText(R.string.onboarding_for_you_hint)
        }, spaced(theme, Metrics.SPACE_S))
        val more = Button(context, theme, clock, Button.Kind.SECONDARY).apply {
            setText(R.string.onboarding_more)
            visibility = View.GONE
            setOnClickListener { picker?.let { addRecommendations(it.showMore()) } }
        }
        this.more = more
        columns[FOR_YOU].addView(more, spaced(theme, Metrics.SPACE_L))

        val startButton = Button(context, theme, clock).apply {
            isEnabled = false
            visibility = View.INVISIBLE
            setOnClickListener { saveChosen() }
        }
        this.startButton = startButton
        val startParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM,
        ).apply { setMargins(edge, 0, edge, edge) }
        val root = FrameLayout(context).apply {
            setBackgroundColor(theme.palette.background)
            addView(column, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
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
            columns.forEach { it.setPadding(edge, 0, edge, startRoom + bar) }
            insets
        }
        // The navigator adds the screen after the window handed out its insets: ask for them again.
        root.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) {
                view.requestApplyInsets()
                startBuilding()
            }

            override fun onViewDetachedFromWindow(view: View) = stopBuilding()
        })
        this.root = root
        // Down is the button's height and margins below the screen's edge, and out of the way of touches.
        startShown = AnimatedValue(clock, 0f, threshold = 0.001f) { shown ->
            val hidden = startButton.height + startParams.bottomMargin + edge
            startButton.translationY = (1f - shown) * (if (hidden > edge) hidden else startRoom)
            startButton.visibility = if (shown > 0f) View.VISIBLE else View.INVISIBLE
        }

        loadSuggestions { loaded -> loaded.fold(::showSuggestions) { showMissing(context, theme, it) } }
        return root
    }

    /** The translations in one row that scrolls sideways. */
    private fun translationRow(context: Context, theme: Theme): View {
        val edge = theme.dp(Metrics.SCREEN_EDGE)
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(edge, 0, edge, 0)
        }
        chips = translations.associate { translation ->
            translation.id to Chip(context, theme, clock).apply {
                text = translation.name
                isSelected = translation.id == translationId
                setOnClickListener { choose(translation.id) }
            }
        }
        chips.values.forEachIndexed { i, chip ->
            row.addView(chip, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { if (i > 0) marginStart = theme.dp(Metrics.SPACE_S) })
        }
        return HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            clipToPadding = false
            addView(row)
        }
    }

    private fun showSuggestions(data: SuggestionData) {
        val translation = translations.firstOrNull { it.id == translationId } ?: return
        this.data = data
        picker = PassagePicker(data.suggestions, translation, shownIds, chosenIds)
        layOut()
    }

    /** The bundled suggestions could not be read: a calm line in their place, and nothing to choose. */
    private fun showMissing(context: Context, theme: Theme, error: Throwable) {
        Log.e(LOG_TAG, "Suggestions could not be read", error)
        columns.getOrNull(FOR_YOU)?.addView(Label(context, theme, TextStyle.BODY, theme.palette.textSecond).apply {
            setText(R.string.onboarding_suggestions_missing)
        }, spaced(theme, Metrics.SPACE_M))
    }

    /**
     * Lays out every page again for the picker's translation: the recommendations at once, Topics
     * and All a few cards a frame after them.
     */
    private fun layOut() {
        val picker = picker ?: return
        steps.clear()
        cards.clear()
        textless.clear()
        waits.forEach { it.cancel() }
        waits.clear()
        val forYou = columns[FOR_YOU]
        // The hint stays first and the more button last.
        while (forYou.childCount > 2) forYou.removeViewAt(1)
        columns[TOPICS].removeAllViews()
        columns[ALL].removeAllViews()
        addRecommendations(picker.shown)

        val theme = theme()
        picker.topics.forEach { topic ->
            steps += {
                columns[TOPICS].addView(
                    Label(forYou.context, theme, TextStyle.OVERLINE, theme.palette.accent).apply { setText(topic.theme.title) },
                    spaced(theme, if (columns[TOPICS].childCount == 0) Metrics.SPACE_S else Metrics.SPACE_XXL),
                )
            }
            topic.passages.take(TOPIC_PASSAGES).forEach { passage ->
                steps += { columns[TOPICS].addView(card(passage, TOPICS), spaced(theme, Metrics.SPACE_M)) }
            }
        }
        picker.inBibleOrder.forEach { passage ->
            steps += {
                val first = columns[ALL].childCount == 0
                columns[ALL].addView(card(passage, ALL), spaced(theme, if (first) Metrics.SPACE_S else Metrics.SPACE_M))
            }
        }
        startBuilding()
    }

    private fun startBuilding() {
        if (buildingAdded || steps.isEmpty() || root?.isAttachedToWindow != true) return
        buildingAdded = true
        clock.add(building)
    }

    private fun stopBuilding() {
        buildingAdded = false
        clock.remove(building)
    }

    /**
     * Puts cards for [passages] at the end of the recommendations. They rise in on the move
     * spring, each from a little further down than the one above, so they arrive one after another.
     */
    private fun addRecommendations(passages: List<SuggestedPassage>) {
        val picker = picker ?: return
        val theme = theme()
        val forYou = columns[FOR_YOU]
        val rise = theme.dp(Metrics.SPACE_XXL).toFloat()
        passages.forEachIndexed { i, passage ->
            val card = card(passage, FOR_YOU)
            forYou.addView(card, forYou.childCount - 1, spaced(theme, Metrics.SPACE_M))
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

    /** A card for [passage] on the page [page], chosen and let go together with its cards on the other pages. */
    private fun card(passage: SuggestedPassage, page: Int): SuggestionCard {
        val picker = picker ?: error("cards come only with a picker")
        val data = data ?: error("cards come only with the suggestions")
        val translation = picker.translation
        val address = passage.addressIn(translation.id)
        val text = data.texts.text(translation.id, passage) ?: address?.let { texts.text(translation.id, it) }
        val card = SuggestionCard(columns[page].context, theme(), clock, address?.format(translation.language).orEmpty(), text)
        card.isSelected = picker.isChosen(passage)
        card.setOnClickListener {
            val chosen = picker.toggle(passage)
            cards[passage.id]?.forEach { it.isSelected = chosen }
            followChoices()
        }
        cards.getOrPut(passage.id) { mutableListOf() } += card
        if (text == null && address != null) {
            // The wait outlives the screen when no text comes: it holds the card only weakly.
            val held = WeakReference(card)
            textless += Textless(page, card) { texts.ask(translation.id, address) { held.get()?.showText(it) } }
        }
        return card
    }

    /**
     * Asks for the text of the cards without it that are laid out on a page in sight, within a
     * screen's height of the part of the page in sight.
     */
    private fun askInSight() {
        if (textless.isEmpty()) return
        val position = pages?.position ?: return
        val asked = textless.filter { entry ->
            val scroll = scrolls[entry.page]
            abs(entry.page - position) < 1f && entry.card.isLaidOut &&
                entry.card.bottom > scroll.scrollY - scroll.height &&
                entry.card.top < scroll.scrollY + 2 * scroll.height
        }
        if (asked.isEmpty()) return
        textless.removeAll(asked)
        asked.forEach { entry -> entry.ask()?.let(waits::add) }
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

    /**
     * The start button is up, saying how many passages are chosen, while some passage is chosen,
     * and down while none is.
     */
    private fun followChoices() {
        val count = picker?.chosen?.size ?: 0
        startButton?.let { button ->
            if (count > 0) button.text = button.context.getString(R.string.onboarding_start, count)
            button.isEnabled = count > 0 && !saving
        }
        startShown?.animateTo(if (count > 0) 1f else 0f, Motion.MOVE)
    }

    override fun parts(): List<View> = parts

    override fun save(out: Bundle) {
        out.putString(TRANSLATION, translationId)
        val picker = picker
        out.putStringArrayList(SHOWN, ArrayList(picker?.shown?.map { it.id } ?: shownIds))
        out.putStringArrayList(CHOSEN, ArrayList(picker?.chosen?.map { it.id } ?: chosenIds))
        out.putInt(PAGE, pages?.current ?: page)
    }

    private fun spaced(theme: Theme, topDp: Int) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
    ).apply { topMargin = theme.dp(topDp) }

    private fun edged(theme: Theme, topDp: Int) = spaced(theme, topDp).apply {
        leftMargin = theme.dp(Metrics.SCREEN_EDGE)
        rightMargin = theme.dp(Metrics.SCREEN_EDGE)
    }

    companion object {
        /** The pages, in the order they lie side by side. */
        const val FOR_YOU = 0
        const val TOPICS = 1
        const val ALL = 2
        private const val PAGES = 3

        /** Below the status bar, as on the other screens. */
        private const val TOP = 48

        /** How many passages a topic shows. */
        private const val TOPIC_PASSAGES = 3

        /** How many cards or headings of Topics and All are built in one frame. */
        private const val STEPS_PER_FRAME = 8

        private const val TRANSLATION = "translation"
        private const val SHOWN = "shown"
        private const val CHOSEN = "chosen"
        private const val PAGE = "page"
        private const val LOG_TAG = "Onboarding"

        /** The ids of the pages' scrolling views, one after another. */
        private const val SCROLL = 1

        /** The translation [save] wrote, or null when it wrote none. */
        fun translationId(state: Bundle): String? = state.getString(TRANSLATION)

        /** The recommendations [save] wrote as in sight, top to bottom. */
        fun shownIds(state: Bundle): List<String> = state.getStringArrayList(SHOWN).orEmpty()

        /** The passages [save] wrote as chosen, in the order they were chosen. */
        fun chosenIds(state: Bundle): List<String> = state.getStringArrayList(CHOSEN).orEmpty()

        /** The page [save] wrote as in sight. */
        fun page(state: Bundle): Int = state.getInt(PAGE, FOR_YOU)
    }
}
