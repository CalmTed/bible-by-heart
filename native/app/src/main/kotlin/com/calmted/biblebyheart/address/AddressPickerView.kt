package com.calmted.biblebyheart.address

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.address.AddressPick.Step
import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.data.NamedTranslation
import com.calmted.biblebyheart.translations.OwnText
import com.calmted.biblebyheart.translations.ShippedTranslation
import com.calmted.biblebyheart.translations.TranslationNames
import com.calmted.biblebyheart.ui.kit.Button
import com.calmted.biblebyheart.ui.kit.Chip
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.motion.AnimatedValue
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Motion
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * An address being picked, in three steps that each fit in the view: the books, named in the
 * translation's language, then the book's chapters, then the chapter's verses. With
 * [translations] the books have them in a sideways row above them, "My own text" last, starting
 * from [translationId]; with none the translation stays [translationId]. One tap picks a verse
 * and the button rises; a tap on a later verse makes a range; a tap after that starts again. Once
 * a verse is picked the picker can go on into the next chapter, keeping the start. The title and
 * the button, whose text [buttonText] makes from the address, say what is picked so far. A pick
 * too long to learn as one passage keeps the button dim and says so.
 *
 * Each step slides in from the side it comes from, and [stepBack] slides it back. The view opens
 * at [pick], a pick that fits the translation's numbering. Own text names its books and numbers its
 * verses as [OwnText] says for [interfaceLanguage]. [heading] places the title, so a screen can set
 * its own buttons beside it. The button hands the translation and the address to [picked].
 */
class AddressPickerView(
    context: Context,
    private val theme: Theme,
    private val clock: FrameClock,
    private val translations: List<ShippedTranslation>,
    private val interfaceLanguage: BookNameLanguage,
    translationId: String,
    pick: AddressPick,
    private val buttonText: (address: String) -> String,
    heading: (title: View) -> View,
    private val picked: (translationId: String, address: Address) -> Unit,
    /** The translation a picker goes back to when [translationId] is neither offered nor named. */
    private val fallback: String,
) : FrameLayout(context) {
    /** The chosen translation's id, one of [translations] or [OwnText.ID]. */
    var translationId: String = translationId
        private set

    var pick: AddressPick = pick
        private set

    /** The translations the person named, by id, once read; their names and book names come from them. */
    private var named: Map<String, NamedTranslation> = emptyMap()

    /** Room kept free under the steps and the button, such as for the navigation bar. */
    var bottomInset: Int = 0
        set(value) {
            if (field == value) return
            field = value
            addParams.bottomMargin = edge + value
            addButton.layoutParams = addParams
            shown?.let { padBottom(it, shownStep) }
        }

    val canStepBack: Boolean
        get() = pick.step != Step.BOOK

    private val language: BookNameLanguage
        get() = TranslationNames.language(translationId, named, interfaceLanguage)

    private val numbering: Numbering
        get() = OwnText.numbering(translationId, interfaceLanguage)

    private val edge = theme.dp(Metrics.SCREEN_EDGE)
    private val title = Label(context, theme, TextStyle.TITLE)
    private val subtitle = Label(context, theme, TextStyle.CAPTION, theme.palette.textSecond)
    private val body = FrameLayout(context)
    private val addButton = Button(context, theme, clock).apply {
        visibility = View.INVISIBLE
        setOnClickListener { add() }
    }
    private val addParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM).apply {
        setMargins(edge, 0, edge, edge)
    }

    // Down is the button's height and margins below the view's edge, and out of the way of touches.
    private val addShown = AnimatedValue(clock, 0f, threshold = 0.001f) { shownShare ->
        addButton.translationY = (1f - shownShare) * (addButton.height + addParams.bottomMargin + edge)
        addButton.visibility = if (shownShare > 0f) View.VISIBLE else View.INVISIBLE
    }
    private var slide: AnimatedValue? = null

    /** The step in sight, and what [refresh] changes in it without building it again. */
    private var shown: View? = null
    private var shownStep: Step? = null
    private var shownChapter: Int? = null
    private var cells: List<PickerCell> = emptyList()
    private var chips: Map<String, Chip> = emptyMap()
    private var status: Label? = null
    private var goOn: Chip? = null

    /** The title row, then the steps: the parts that move in one by one with the view's screen. */
    val parts: List<View>

    init {
        val titles = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(title)
            addView(subtitle)
        }
        val titleRow = heading(titles)
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(titleRow, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { setMargins(edge, 0, edge, 0) })
            addView(body, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                topMargin = theme.dp(Metrics.SPACE_L)
            })
        }
        parts = listOf(titleRow, body)
        addView(column, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(addButton, addParams)
        showStep(STILL)
        // A picker built again with a verse picked shows its button in place, without rising.
        addShown.snapTo(if (pick.address != null) 1f else 0f)
    }

    /** Goes back one step; at the books it does nothing. */
    fun stepBack() {
        pick.back()?.let { move(it, BACKWARD) }
    }

    /** Hands the picked address on, unless nothing is picked or it is too long. */
    fun add() {
        addable(pick, translationId, interfaceLanguage)?.let { picked(translationId, it) }
    }

    /** Goes to [next]; a new step or chapter slides in from the side of [direction]. */
    private fun move(next: AddressPick, direction: Int) {
        pick = next
        if (next.step != shownStep || next.chapter != shownChapter) showStep(direction) else refresh()
    }

    private fun chooseTranslation(id: String) {
        if (id == translationId || shownStep != Step.BOOK) return
        translationId = id
        chips.forEach { (chipId, chip) -> chip.isSelected = chipId == id }
        cells.forEachIndexed { book, cell ->
            cell.label = BookTitles.short(book, language)
            cell.contentDescription = BookTitles.long(book, language)
        }
        refresh()
    }

    /**
     * Builds the step of [pick] and brings it in: from the right going [FORWARD], from the left
     * going [BACKWARD], at once when [STILL]. The step it replaces drifts a little the other way
     * and fades.
     */
    private fun showStep(direction: Int) {
        slide?.stop()
        val old = shown
        for (i in body.childCount - 1 downTo 0) {
            val child = body.getChildAt(i)
            if (child != old) body.removeView(child)
        }
        old?.translationX = 0f
        old?.alpha = 1f
        val next = when (pick.step) {
            Step.BOOK -> books()
            Step.CHAPTER -> chapters()
            Step.VERSE -> verses()
        }
        shown = next
        shownStep = pick.step
        shownChapter = pick.chapter
        padBottom(next, pick.step)
        body.addView(next, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        if (old != null && direction != STILL) {
            val width = body.width.toFloat().coerceAtLeast(1f)
            next.translationX = direction * width
            slide = AnimatedValue(clock, 0f, threshold = 0.001f) { v ->
                old.translationX = -direction * v * width * DRIFT
                old.alpha = 1f - v.coerceIn(0f, 1f)
                next.translationX = direction * (1f - v) * width
            }.also { it.animateTo(1f, Motion.MOVE) { body.removeView(old) } }
        } else if (old != null) {
            body.removeView(old)
        }
        refresh()
    }

    /** Keeps the bottom of [step]'s view clear of [bottomInset], and in the verses of the button. */
    private fun padBottom(view: View, step: Step?) {
        val bottom = if (step == Step.VERSE) theme.dp(Metrics.BUTTON_HEIGHT) + 2 * edge else edge
        view.setPadding(view.paddingLeft, view.paddingTop, view.paddingRight, bottom + bottomInset)
    }

    private fun books(): View {
        val column = stepColumn()
        if (translations.isNotEmpty()) column.addView(translationRow())
        val grid = PickerGrid(context, theme.dp(MAX_CELL))
        cells = (0 until Address.BOOK_COUNT).map { book ->
            PickerCell(context, theme, clock, BookTitles.short(book, language), BookTitles.long(book, language)) {
                move(pick.withBook(book), FORWARD)
            }.also(grid::addView)
        }
        column.addView(grid, gridParams(Metrics.SPACE_L))
        return column
    }

    /** The translations and own text in one row that scrolls sideways; another one renames the books at once. */
    private fun translationRow(): View {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(edge, 0, edge, 0)
        }
        val names = PickerTranslations.offered(translations, named) + (OwnText.ID to context.getString(R.string.own_text))
        chips = names.associate { (id, name) ->
            id to Chip(context, theme, clock).apply {
                text = name
                isSelected = id == translationId
                setOnClickListener { chooseTranslation(id) }
            }
        }
        chips.values.forEachIndexed { i, chip ->
            row.addView(chip, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { if (i > 0) marginStart = theme.dp(Metrics.SPACE_S) })
        }
        return HorizontalScrollView(context).apply {
            // An id lets the platform keep the scroll position when the screen is built again.
            id = TRANSLATION_ROW
            isHorizontalScrollBarEnabled = false
            clipToPadding = false
            addView(row)
        }
    }

    private fun chapters(): View {
        val book = pick.book ?: 0
        val column = stepColumn()
        column.addView(overline(context.getString(R.string.address_picker_chapter)), edged())
        val grid = PickerGrid(context, theme.dp(MAX_CELL))
        cells = (1..numbering.chapterCount(book)).map { chapter ->
            PickerCell(context, theme, clock, "$chapter", "$chapter") { move(pick.withChapter(chapter), FORWARD) }
                .also(grid::addView)
        }
        column.addView(grid, gridParams(Metrics.SPACE_S))
        return column
    }

    private fun verses(): View {
        val book = pick.book ?: 0
        val chapter = pick.chapter ?: 1
        val column = stepColumn()
        column.addView(overline(context.getString(R.string.address_picker_verses_of, chapter)), edged())
        val status = Label(context, theme, TextStyle.CAPTION, theme.palette.textSecond)
        this.status = status
        column.addView(status, edged().apply { topMargin = theme.dp(Metrics.SPACE_XS) })
        val grid = PickerGrid(context, theme.dp(MAX_CELL))
        cells = (1..numbering.lastVerse(book, chapter)).map { verse ->
            PickerCell(context, theme, clock, "$verse", "$verse") { move(pick.tap(verse), STILL) }
                .also(grid::addView)
        }
        column.addView(grid, gridParams(Metrics.SPACE_S))
        val goOn = Chip(context, theme, clock).apply {
            text = context.getString(R.string.address_picker_go_on, chapter + 1)
            setOnClickListener { if (pick.canGoOn(numbering)) move(pick.goOn(numbering), FORWARD) }
        }
        this.goOn = goOn
        column.addView(goOn, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            topMargin = theme.dp(Metrics.SPACE_S)
        })
        return column
    }

    /** Shows what [pick] is now: the title, the marks, the line under the verses and the button. */
    private fun refresh() {
        val book = pick.book
        val address = pick.address
        val tooLong = pick.tooLong(numbering)
        title.text = when {
            book == null -> context.getString(R.string.address_picker_title)
            address != null -> address.format(language)
            pick.chapter != null -> "${BookTitles.long(book, language)} ${pick.chapter}"
            else -> BookTitles.long(book, language)
        }
        subtitle.text = if (translationId == OwnText.ID) {
            context.getString(R.string.own_text)
        } else {
            TranslationNames.of(translationId, named).orEmpty()
        }
        subtitle.visibility = if (book == null || subtitle.text.isEmpty()) View.GONE else View.VISIBLE
        if (pick.step == Step.VERSE) {
            cells.forEachIndexed { i, cell -> cell.mark = pick.mark(i + 1) }
            status?.setText(
                when {
                    tooLong -> R.string.address_picker_too_long
                    pick.start == null -> R.string.address_picker_tap_first
                    pick.end == null -> R.string.address_picker_tap_later
                    else -> R.string.address_picker_tap_again
                },
            )
            goOn?.visibility = if (pick.canGoOn(numbering)) View.VISIBLE else View.INVISIBLE
        }
        if (address != null) addButton.text = buttonText(address.format(language))
        addButton.isEnabled = address != null && !tooLong
        val target = if (address != null) 1f else 0f
        if (addShown.target != target) addShown.animateTo(target, Motion.MOVE)
    }

    /**
     * Takes the translations the person named, once read: they are listed after the shipped ones, and
     * the books take their language. A translation none of them holds goes back to [fallback].
     */
    fun offerNamed(read: Map<String, NamedTranslation>) {
        named = read
        if (!PickerTranslations.offers(translationId, translations, named)) {
            translationId = fallback
            pick = AddressPick()
        }
        showStep(STILL)
    }

    private fun stepColumn() = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

    private fun overline(text: String) =
        Label(context, theme, TextStyle.OVERLINE, theme.palette.accent).apply { this.text = text }

    private fun edged() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
    ).apply { setMargins(edge, 0, edge, 0) }

    /** The grid takes the room the step leaves, its cells reaching half the screen's edge from the sides. */
    private fun gridParams(topDp: Int) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f,
    ).apply {
        val half = edge / 2
        setMargins(half, theme.dp(topDp), half, 0)
    }

    companion object {
        /** The address [pick] has come to in [translationId], unless nothing is picked or it is too long to learn. */
        fun addable(pick: AddressPick, translationId: String, interfaceLanguage: BookNameLanguage): Address? =
            pick.address?.takeIf { !pick.tooLong(OwnText.numbering(translationId, interfaceLanguage)) }

        private const val TRANSLATION_ROW = 1

        /** The largest a cell grows, in dp, when few of them share the room. */
        private const val MAX_CELL = 62

        /** How far the leaving step drifts, as a share of the width. */
        private const val DRIFT = 0.3f

        private const val FORWARD = 1
        private const val BACKWARD = -1
        private const val STILL = 0
    }
}
