package com.calmted.biblebyheart.onboarding

import android.content.Context
import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.feedback.ReportButton
import com.calmted.biblebyheart.suggestions.SuggestedPassage
import com.calmted.biblebyheart.suggestions.SuggestionKey
import com.calmted.biblebyheart.suggestions.SuggestionText
import com.calmted.biblebyheart.suggestions.Suggestions
import com.calmted.biblebyheart.translations.EsvCredit
import com.calmted.biblebyheart.translations.Requests
import com.calmted.biblebyheart.translations.ShippedTranslation
import com.calmted.biblebyheart.translations.TextRequests
import com.calmted.biblebyheart.translations.TextWait
import com.calmted.biblebyheart.translations.TranslationNames
import com.calmted.biblebyheart.ui.kit.BottomBackdrop
import com.calmted.biblebyheart.ui.kit.BottomInset
import com.calmted.biblebyheart.ui.kit.Button
import com.calmted.biblebyheart.ui.kit.Chip
import com.calmted.biblebyheart.ui.kit.Entrance
import com.calmted.biblebyheart.ui.kit.Fold
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.kit.esvCreditLink
import com.calmted.biblebyheart.ui.kit.PageSwitch
import com.calmted.biblebyheart.ui.kit.Pages
import com.calmted.biblebyheart.ui.kit.ScrollPosition
import com.calmted.biblebyheart.ui.kit.SystemBars
import com.calmted.biblebyheart.ui.kit.TextLink
import com.calmted.biblebyheart.ui.kit.TopInset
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
 * Under it the suggested passages, from the list [loadSuggestions] hands over (see
 * [PassagePicker]), lie on three pages side by side, swiped between or picked with the switch
 * above them: For you, the recommendations, more of them on request; Topics, each with its most
 * learned passages and "All N ›" that opens it in place to all of them; All, in Bible order. A
 * passage chosen on one page is chosen on every page.
 *
 * At the end of every page, set apart, "Add your own" runs [addOwn], which leads through the
 * passage editor; a passage made there comes back through [add] and joins the chosen ones as a
 * card at the top of For you, let go and chosen again like the others. Its address is written as
 * [OwnText] says for [interfaceLanguage] when it is own text.
 *
 * The start button rises from the bottom, in reach of the thumb, once a passage is chosen, and
 * says how many are. Tapping it hands the chosen passages, with the text the picker has for them,
 * and the added ones to [save]; once they are saved, [start] goes on. A passage shows its address
 * alone until its text arrives, asked for once its card comes near sight, and which may come only
 * once the phone is online: from [suggestionTexts], many passages a request, or, for a passage
 * that has none there (every ESV one), from [texts] address by address. [shownIds],
 * [chosenIds], [page], [openedTopics] and [added] restore the picker as it was left. The bug beside
 * the title runs [report].
 *
 * Opened [adding] to the passages of someone who has some, the button says "Add" instead of
 * "Start learning", and the suggestions wait for the passages [loadHeld] hands over, on the main
 * thread, to leave out those saved already (see [PassagePicker]).
 */
class OnboardingScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    private val translations: List<ShippedTranslation>,
    private val interfaceLanguage: BookNameLanguage,
    translationId: String,
    private val loadSuggestions: (onLoaded: (Result<Suggestions>) -> Unit) -> Unit,
    private val texts: TextRequests,
    private val suggestionTexts: Requests<SuggestionKey, SuggestionText>,
    private val save: (
        translationId: String, chosen: List<ChosenPassage>, added: List<AddedPassage>, onSaved: (Result<Unit>) -> Unit,
    ) -> Unit,
    val start: () -> Unit,
    val addOwn: () -> Unit,
    val report: () -> Unit,
    private val shownIds: List<String> = emptyList(),
    private val chosenIds: List<String> = emptyList(),
    private val page: Int = FOR_YOU,
    private val openedTopics: List<String> = emptyList(),
    added: List<AddedPassage> = emptyList(),
    private val adding: Boolean = false,
    private val loadHeld: (onLoaded: (List<PassagePicker.Held>) -> Unit) -> Unit = { it(emptyList()) },
    restoredScrollY: Int = 0,
) : Screen() {
    /** The chosen translation's id. */
    var translationId: String = translationId
        private set

    /** The passages added by hand, in the order they were added, chosen or let go. */
    var added: List<AddedPassage> = added
        private set

    private var parts: List<View> = emptyList()
    private var chips: Map<String, Chip> = emptyMap()

    private var picker: PassagePicker? = null
    private var pages: Pages? = null
    private var root: View? = null

    /** The columns of the three pages, and the scrolling views around them, in page order. */
    private var columns: List<LinearLayout> = emptyList()
    private var scrolls: List<ScrollView> = emptyList()

    /** The scroll position of the page in sight; it is attached to that page's scroll view when saved or restored. */
    private val scrollPosition = ScrollPosition(restoredScrollY)
    private var more: Button? = null
    private var startButton: Button? = null
    private var startShown: AnimatedValue? = null

    /** The picker opened and its first cards have not risen in yet. */
    private var opens = false

    /** Every card in sight on any page, by passage id: a passage has a card on more than one page. */
    private val cards = HashMap<String, MutableList<SuggestionCard>>()

    /** Cards still without text, asked for once they come near sight. */
    private val textless = mutableListOf<Textless>()

    private class Textless(val page: Int, val card: SuggestionCard, val ask: () -> Unit)

    /** The waits for the text of the cards in sight, let go when the cards are replaced. */
    private val waits = mutableListOf<TextWait>()

    /**
     * The cards and headings of Topics and All still to build, a few a frame so building them never
     * stalls a frame; [building] runs while the screen is in the window.
     */
    private val steps = ArrayDeque<() -> Unit>()
    private val building = FrameClock.Listener {
        repeat(STEPS_PER_FRAME) { steps.removeFirstOrNull()?.invoke() }
        if (steps.isEmpty()) {
            stopBuilding()
            // The page's cards are all in only now, so its saved scroll position is applied here.
            attachToPage()
            scrollPosition.restoreAfterRows()
        }
    }
    private var buildingAdded = false

    /** Names the ESV's owner while some passage here shows its text. */
    private var esvFold: Fold? = null

    /** The chosen passages are being saved: the start button waits, so they are saved once. */
    private var saving = false

    /** Chooses the translation [id], one of [translations]. */
    fun choose(id: String) {
        val translation = translations.firstOrNull { it.id == id } ?: return
        translationId = id
        chips.forEach { (chipId, chip) -> chip.isSelected = chipId == id }
        esvFold?.show(showsEsv())
        val picker = picker ?: return
        picker.switchTo(translation)
        layOut()
    }

    private fun showsEsv(): Boolean = EsvCredit.due(added.map { it.translationId } + translationId)

    override fun createView(context: Context): View {
        val theme = theme()
        val edge = theme.dp(Metrics.SCREEN_EDGE)
        val gap = theme.dp(BottomInset.GAP)
        val startRoom = theme.dp(Metrics.BUTTON_HEIGHT + Metrics.SCREEN_EDGE) + gap
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        val title = Label(context, theme, TextStyle.TITLE).apply { setText(R.string.onboarding_title) }
        column.addView(ReportButton.titleRow(context, theme, clock, title, report), edged(theme, 0))
        column.addView(translationRow(context, theme), LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { topMargin = theme.dp(Metrics.SPACE_L) })

        val credit = FrameLayout(context).apply {
            addView(esvCreditLink(context, theme, clock), FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT))
        }
        val esvFold = Fold(context, clock, credit, open = showsEsv())
        this.esvFold = esvFold
        column.addView(esvFold, edged(theme, 0))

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

        val more = Button(context, theme, clock, Button.Kind.SECONDARY).apply {
            setText(R.string.onboarding_more)
            visibility = View.GONE
            setOnClickListener { picker?.let { addRecommendations(it.showMore()) } }
        }
        this.more = more
        columns[FOR_YOU].addView(more, spaced(theme, Metrics.SPACE_L))
        columns[FOR_YOU].addView(addOwnButton(context, theme), spaced(theme, Metrics.SPACE_XXL))
        added.indices.forEach { i -> columns[FOR_YOU].addView(addedCard(i), i, spaced(theme, Metrics.SPACE_M)) }

        val startButton = Button(context, theme, clock).apply {
            isEnabled = false
            visibility = View.INVISIBLE
            setOnClickListener { saveChosen() }
        }
        this.startButton = startButton
        val startParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM,
        ).apply { setMargins(edge, 0, edge, gap) }
        val backdrop = BottomBackdrop(context, theme).apply { visibility = View.INVISIBLE }
        val root = FrameLayout(context).apply {
            setBackgroundColor(theme.palette.background)
            addView(column, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
            addView(backdrop, backdrop.frameParams())
            addView(startButton, startParams)
        }
        // The window reaches under the system bars from Android 15 on: the button sits above the navigation
        // bar, the title below the status bar.
        SystemBars.follow(root) { top, bar, _ ->
            column.setPadding(0, top + theme.dp(TopInset.GAP), 0, 0)
            startParams.bottomMargin = gap + bar
            startButton.layoutParams = startParams
            backdrop.fit(startParams.bottomMargin)
            columns.forEach { it.setPadding(edge, 0, edge, startRoom + bar) }
        }
        root.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) = startBuilding()

            override fun onViewDetachedFromWindow(view: View) = stopBuilding()
        })
        this.root = root
        // Down is the button's height and margins below the screen's edge, and out of the way of touches.
        startShown = AnimatedValue(clock, 0f, threshold = 0.001f) { shown ->
            val hidden = startButton.height + startParams.bottomMargin + edge
            startButton.translationY = (1f - shown) * (if (hidden > edge) hidden else startRoom)
            startButton.visibility = if (shown > 0f) View.VISIBLE else View.INVISIBLE
            backdrop.alpha = shown
            backdrop.visibility = startButton.visibility
        }
        // Passages added by hand are chosen before the suggestions arrive.
        followChoices()

        loadSuggestions { loaded ->
            loaded.fold({ suggestions -> loadHeld { held -> showSuggestions(suggestions, held) } }) { showMissing(context, theme, it) }
        }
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

    private fun showSuggestions(suggestions: Suggestions, held: List<PassagePicker.Held>) {
        val translation = translations.firstOrNull { it.id == translationId } ?: return
        picker = PassagePicker(suggestions, translation, shownIds, chosenIds, openedTopics, held)
        layOut(rise = opens)
        opens = false
    }

    /** The cards in sight rise in, at once or when the suggestions are there. */
    override fun opened() {
        if (picker == null) {
            opens = true
            return
        }
        val page = pages?.current ?: return
        val scroll = scrolls.getOrNull(page) ?: return
        val column = columns.getOrNull(page) ?: return
        val inSight = scroll.scrollY..(scroll.scrollY + scroll.height)
        (0 until column.childCount).map(column::getChildAt)
            .filter { it.visibility == View.VISIBLE && it.bottom > inSight.first && it.top < inSight.last }
            .forEachIndexed { i, view -> riseIn(view, i) }
    }

    /** The suggestions could not be read: a calm line in their place, and nothing to choose. */
    private fun showMissing(context: Context, theme: Theme, error: Throwable) {
        Log.e(LOG_TAG, "Suggestions could not be read", error)
        columns.getOrNull(FOR_YOU)?.addView(Label(context, theme, TextStyle.BODY, theme.palette.textSecond).apply {
            setText(R.string.onboarding_suggestions_missing)
        }, added.size, spaced(theme, Metrics.SPACE_M))
    }

    /**
     * Lays out every page again for the picker's translation: the recommendations at once, Topics
     * and All a few cards a frame after them. The recommendations rise in with [rise].
     */
    private fun layOut(rise: Boolean = true) {
        val picker = picker ?: return
        steps.clear()
        cards.clear()
        textless.clear()
        waits.forEach { it.cancel() }
        waits.clear()
        val forYou = columns[FOR_YOU]
        // The added cards stay first, the more and add-own buttons last.
        val firstSuggested = added.size
        while (forYou.childCount > firstSuggested + 2) forYou.removeViewAt(firstSuggested)
        columns[TOPICS].removeAllViews()
        columns[ALL].removeAllViews()
        addRecommendations(picker.shown, rise)

        val theme = theme()
        picker.topics.forEach { topic ->
            val heading = TopicHeading(topic)
            steps += {
                val first = columns[TOPICS].childCount == 0
                columns[TOPICS].addView(topicHeading(heading), spaced(theme, if (first) Metrics.SPACE_S else Metrics.SPACE_XXL))
            }
            picker.inSight(topic).indices.forEach { i -> steps += { fillTopic(heading, i + 1, rise = false) } }
        }
        steps += { columns[TOPICS].addView(addOwnButton(columns[TOPICS].context, theme), spaced(theme, Metrics.SPACE_XXL)) }
        picker.inBibleOrder.forEach { passage ->
            steps += {
                val first = columns[ALL].childCount == 0
                columns[ALL].addView(card(passage, ALL), spaced(theme, if (first) Metrics.SPACE_S else Metrics.SPACE_M))
            }
        }
        steps += { columns[ALL].addView(addOwnButton(columns[ALL].context, theme), spaced(theme, Metrics.SPACE_XXL)) }
        startBuilding()
    }

    /** A topic on the Topics page: its heading row, once built, and how many of its cards are under it. */
    private class TopicHeading(val topic: PassagePicker.Topic) {
        var row: View? = null
        var built = 0
    }

    /**
     * The heading row of [heading]'s topic: its name, and "All N ›" beside it while opening the
     * topic would bring more of its passages.
     */
    private fun topicHeading(heading: TopicHeading): View {
        val picker = picker ?: error("topics come only with a picker")
        val theme = theme()
        val context = columns[TOPICS].context
        // The name has the link's room above and below, so a heading is as tall with the link as without.
        val room = theme.dp(TextLink.ROOM)
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(
                Label(context, theme, TextStyle.OVERLINE, theme.palette.accent).apply {
                    text = heading.topic.theme.name(interfaceLanguage)
                    setPadding(0, room, 0, room)
                },
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
            )
        }
        if (picker.canOpen(heading.topic)) {
            row.addView(TextLink(context, theme, clock).apply {
                text = context.getString(R.string.onboarding_topic_all, heading.topic.passages.size)
                setOnClickListener { openTopic(heading, this) }
            })
        }
        heading.row = row
        return row
    }

    /**
     * Opens [heading]'s topic in place: [link] fades away and the rest of the topic's passages
     * rise in under the ones in sight, built ahead of whatever else is waiting to be built.
     */
    private fun openTopic(heading: TopicHeading, link: TextLink) {
        val picker = picker ?: return
        val added = picker.open(heading.topic)
        if (added.isEmpty()) return
        link.isEnabled = false
        AnimatedValue(clock, 1f, threshold = 0.001f) { shown ->
            link.alpha = shown.coerceIn(0f, 1f)
            if (shown <= 0f) link.visibility = View.INVISIBLE
        }.animateTo(0f, Motion.QUICK)
        val count = picker.inSight(heading.topic).size
        for (i in count downTo count - added.size + 1) steps.addFirst { fillTopic(heading, i, rise = true) }
        startBuilding()
    }

    /**
     * Puts cards under [heading] until [count] of its topic's passages in sight have one; with
     * [rise] they rise in as the recommendations do.
     */
    private fun fillTopic(heading: TopicHeading, count: Int, rise: Boolean) {
        val picker = picker ?: return
        val row = heading.row ?: return
        val passages = picker.inSight(heading.topic)
        val column = columns[TOPICS]
        val theme = theme()
        while (heading.built < minOf(count, passages.size)) {
            val card = card(passages[heading.built], TOPICS)
            column.addView(card, column.indexOfChild(row) + 1 + heading.built, spaced(theme, Metrics.SPACE_M))
            val opened = heading.built - PassagePicker.TOPIC_PASSAGES
            if (rise && opened >= 0) riseIn(card, opened % STEPS_PER_FRAME)
            heading.built++
        }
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
     * Puts cards for [passages] at the end of the recommendations. With [rise] they rise in on the
     * move spring, each from a little further down than the one above, so they arrive one after another.
     */
    private fun addRecommendations(passages: List<SuggestedPassage>, rise: Boolean = true) {
        val picker = picker ?: return
        val theme = theme()
        val forYou = columns[FOR_YOU]
        passages.forEachIndexed { i, passage ->
            val card = card(passage, FOR_YOU)
            // Before the more and add-own buttons.
            forYou.addView(card, forYou.childCount - 2, spaced(theme, Metrics.SPACE_M))
            if (rise) riseIn(card, i)
        }
        more?.visibility = if (picker.hasMore) View.VISIBLE else View.GONE
        followChoices()
    }

    private fun riseIn(card: View, order: Int) = Entrance.riseIn(card, order, clock, theme())

    /** A card for [passage] on the page [page], chosen and let go together with its cards on the other pages. */
    private fun card(passage: SuggestedPassage, page: Int): SuggestionCard {
        val picker = picker ?: error("cards come only with a picker")
        val translation = picker.translation
        val address = passage.addressIn(translation.id)
        val key = address?.let { SuggestionKey(translation.id, passage.id, it) }
        val text = key?.let(::textOf)
        val card = SuggestionCard(columns[page].context, theme(), clock, address?.format(translation.language).orEmpty(), text) {
            val chosen = picker.toggle(passage)
            cards[passage.id]?.forEach { it.isSelected = chosen }
            followChoices()
        }
        card.isSelected = picker.isChosen(passage)
        cards.getOrPut(passage.id) { mutableListOf() } += card
        if (text == null && key != null) {
            // The wait outlives the screen when no text comes: it holds the card only weakly.
            val held = WeakReference(card)
            textless += Textless(page, card) { askText(key) { held.get()?.showText(it) } }
        }
        return card
    }

    /** The text of [key] when it has arrived, from either source. */
    private fun textOf(key: SuggestionKey): SuggestionText? =
        suggestionTexts.value(key) ?: texts.text(key.translationId, key.address)?.let(SuggestionText::plain)

    /**
     * Asks for the text of [key] from [suggestionTexts], and from [texts] once that is found to have
     * none; the wait under way is kept in [waits].
     */
    private fun askText(key: SuggestionKey, onText: (SuggestionText) -> Unit) {
        fun byAddress() {
            texts.ask(key.translationId, key.address) { onText(SuggestionText.plain(it)) }?.let(waits::add)
        }
        var bundled: TextWait? = null
        bundled = suggestionTexts.ask(key, onMissing = {
            waits.remove(bundled)
            byAddress()
        }, onValue = onText)
        if (bundled == null) byAddress() else waits += bundled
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
        asked.forEach { it.ask() }
    }

    /**
     * Saves the chosen passages, then starts. A save that fails leaves the choices as they are,
     * says so in a short note, and the button can be tapped again.
     */
    private fun saveChosen() {
        if (saving) return
        val picker = picker
        val translationId = picker?.translation?.id ?: this.translationId
        val chosen = picker?.chosen.orEmpty().mapNotNull { passage ->
            val address = passage.addressIn(translationId) ?: return@mapNotNull null
            ChosenPassage(address, textOf(SuggestionKey(translationId, passage.id, address))?.text)
        }
        val addedChosen = added.filter { it.chosen }
        if (chosen.isEmpty() && addedChosen.isEmpty()) return
        saving = true
        startButton?.isEnabled = false
        save(translationId, chosen, addedChosen) { saved ->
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
        val count = (picker?.chosen?.size ?: 0) + added.count { it.chosen }
        startButton?.let { button ->
            if (count > 0) button.text = button.context.getString(if (adding) R.string.suggested_add else R.string.onboarding_start, count)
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
        out.putStringArrayList(OPENED, ArrayList(picker?.opened?.map { it.code } ?: openedTopics))
        out.putBundle(ADDED, Bundle().apply { added.forEachIndexed { i, passage -> putBundle(i.toString(), passage.write()) } })
        attachToPage()
        scrollPosition.save(out)
    }

    /** Attaches the scroll position to the scroll view of the page in sight. */
    private fun attachToPage() {
        scrolls.getOrNull(pages?.current ?: page)?.let(scrollPosition::attach)
    }

    /**
     * Takes [passage], added by hand, among the chosen ones. When the screen is built, its card rises
     * in at the top of For you, which comes into sight.
     */
    fun add(passage: AddedPassage) {
        added = added + passage
        esvFold?.show(showsEsv())
        val forYou = columns.getOrNull(FOR_YOU) ?: return
        val card = addedCard(added.lastIndex)
        forYou.addView(card, added.lastIndex, spaced(theme(), Metrics.SPACE_M))
        riseIn(card, 0)
        pages?.go(FOR_YOU)
        scrolls[FOR_YOU].smoothScrollTo(0, 0)
        followChoices()
    }

    /** The card of the [index]th passage added by hand: let go and chosen again with its round button. */
    private fun addedCard(index: Int): SuggestionCard {
        val passage = added[index]
        lateinit var card: SuggestionCard
        card = SuggestionCard(
            columns[FOR_YOU].context, theme(), clock, 
            EsvCredit.named(TranslationNames.title(passage.passage.address, passage.translationId, interfaceLanguage), passage.translationId),
            passage.passage.text?.let(SuggestionText::plain),
        ) {
            added = added.mapIndexed { i, other -> if (i == index) other.copy(chosen = !other.chosen) else other }
            card.isSelected = added[index].chosen
            followChoices()
        }
        card.isSelected = passage.chosen
        return card
    }

    /** "Add your own", set apart at the end of a page. */
    private fun addOwnButton(context: Context, theme: Theme): View = Button(context, theme, clock, Button.Kind.SECONDARY).apply {
        setText(R.string.onboarding_add_own)
        setOnClickListener { addOwn() }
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

        /** How many cards or headings of Topics and All are built in one frame. */
        private const val STEPS_PER_FRAME = 8

        private const val TRANSLATION = "translation"
        private const val SHOWN = "shown"
        private const val CHOSEN = "chosen"
        private const val PAGE = "page"
        private const val OPENED = "opened"
        private const val ADDED = "added"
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

        /** The codes of the topics [save] wrote as opened. */
        fun openedTopics(state: Bundle): List<String> = state.getStringArrayList(OPENED).orEmpty()

        /** The passages [save] wrote as added by hand, in the order they were added. */
        fun added(state: Bundle): List<AddedPassage> {
            val added = state.getBundle(ADDED) ?: return emptyList()
            return (0 until added.size()).mapNotNull { i -> added.getBundle(i.toString())?.let(AddedPassage::read) }
        }
    }
}
