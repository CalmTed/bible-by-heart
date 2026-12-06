package com.calmted.biblebyheart.address

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.address.AddressPick.Step
import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.feedback.ReportButton
import com.calmted.biblebyheart.translations.OwnText
import com.calmted.biblebyheart.translations.ShippedTranslation
import com.calmted.biblebyheart.ui.kit.Button
import com.calmted.biblebyheart.ui.kit.Chip
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.motion.AnimatedValue
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Motion
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * Where an address is picked, in three steps that each fit on the screen: the books, named in
 * the translation's language, with the [translations] in a sideways row above them and "My own
 * text" last, starting from [translationId]; then the book's chapters; then the chapter's verses. One tap picks a verse
 * and the Add button rises; a tap on a later verse makes a range; a tap after that starts again.
 * Once a verse is picked the picker can go on into the next chapter, keeping the start. The title
 * and the button say what is picked so far. A pick too long to learn as one passage keeps the
 * button dim and says so.
 *
 * Each step slides in from the side it comes from, and back slides it back; back from the books
 * leaves the picker. The screen opens at [pick], a pick that fits the translation's numbering.
 * Own text names its books and numbers its verses as [OwnText] says for [interfaceLanguage].
 * Add hands the translation and the address to [picked]; the bug runs [report].
 */
class AddressPickerScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    private val translations: List<ShippedTranslation>,
    private val interfaceLanguage: BookNameLanguage,
    translationId: String,
    pick: AddressPick,
    private val picked: (translationId: String, address: Address) -> Unit,
    val report: () -> Unit,
) : Screen() {
    /** The chosen translation's id, one of [translations] or [OwnText.ID]. */
    var translationId: String = translationId
        private set

    var pick: AddressPick = pick
        private set

    private val language: BookNameLanguage
        get() = OwnText.language(translationId, interfaceLanguage) ?: interfaceLanguage

    private val numbering: Numbering
        get() = OwnText.numbering(translationId, interfaceLanguage)

    private var parts: List<View> = emptyList()
    private var title: Label? = null
    private var subtitle: Label? = null
    private var body: FrameLayout? = null
    private var addButton: Button? = null
    private var addShown: AnimatedValue? = null
    private var slide: AnimatedValue? = null

    /** The step in sight, and what [refresh] changes in it without building it again. */
    private var shown: View? = null
    private var shownStep: Step? = null
    private var shownChapter: Int? = null
    private var cells: List<PickerCell> = emptyList()
    private var chips: Map<String, Chip> = emptyMap()
    private var status: Label? = null
    private var goOn: Chip? = null

    /** The navigation bar's height under the screen, which the bottom of every step keeps clear of. */
    private var bar = 0

    override val canStepBack: Boolean
        get() = pick.step != Step.BOOK

    override fun stepBack() {
        pick.back()?.let { move(it, BACKWARD) }
    }

    override fun parts(): List<View> = parts

    override fun createView(context: Context): View {
        val theme = theme()
        val edge = theme.dp(Metrics.SCREEN_EDGE)
        val title = Label(context, theme, TextStyle.TITLE)
        val subtitle = Label(context, theme, TextStyle.CAPTION, theme.palette.textSecond)
        this.title = title
        this.subtitle = subtitle
        val heading = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(title)
            addView(subtitle)
        }
        val titleRow = ReportButton.titleRow(context, theme, clock, heading, report)
        val body = FrameLayout(context)
        this.body = body
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, theme.dp(TOP), 0, 0)
            addView(titleRow, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { setMargins(edge, 0, edge, 0) })
            addView(body, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                topMargin = theme.dp(Metrics.SPACE_L)
            })
        }
        parts = listOf(titleRow, body)

        val addButton = Button(context, theme, clock).apply {
            visibility = View.INVISIBLE
            setOnClickListener { add() }
        }
        this.addButton = addButton
        val addParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM,
        ).apply { setMargins(edge, 0, edge, edge) }
        val root = FrameLayout(context).apply {
            setBackgroundColor(theme.palette.background)
            addView(column, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
            addView(addButton, addParams)
        }
        // Down is the button's height and margins below the screen's edge, and out of the way of touches.
        addShown = AnimatedValue(clock, 0f, threshold = 0.001f) { shownShare ->
            addButton.translationY = (1f - shownShare) * (addButton.height + addParams.bottomMargin + edge)
            addButton.visibility = if (shownShare > 0f) View.VISIBLE else View.INVISIBLE
        }
        // The window reaches under the navigation bar from Android 15 on: the steps and the button sit above it.
        root.setOnApplyWindowInsetsListener { _, insets ->
            bar = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                insets.getInsets(WindowInsets.Type.navigationBars()).bottom
            } else {
                0
            }
            addParams.bottomMargin = edge + bar
            addButton.layoutParams = addParams
            shown?.let { padBottom(it, shownStep) }
            insets
        }
        // The navigator adds the screen after the window handed out its insets: ask for them again.
        root.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) = view.requestApplyInsets()
            override fun onViewDetachedFromWindow(view: View) {}
        })
        showStep(context, theme, STILL)
        // A picker built again with a verse picked shows its button in place, without rising.
        addShown?.snapTo(if (pick.address != null) 1f else 0f)
        return root
    }

    /** Hands the picked address to the caller, unless nothing is picked or it is too long. */
    fun add() {
        val address = pick.address ?: return
        if (pick.tooLong(numbering)) return
        picked(translationId, address)
    }

    /** Goes to [next]; a new step or chapter slides in from the side of [direction]. */
    private fun move(next: AddressPick, direction: Int) {
        pick = next
        val body = body ?: return
        if (next.step != shownStep || next.chapter != shownChapter) {
            showStep(body.context, theme(), direction)
        } else {
            refresh()
        }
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
    private fun showStep(context: Context, theme: Theme, direction: Int) {
        val body = body ?: return
        slide?.stop()
        val old = shown
        for (i in body.childCount - 1 downTo 0) {
            val child = body.getChildAt(i)
            if (child != old) body.removeView(child)
        }
        old?.translationX = 0f
        old?.alpha = 1f
        val next = when (pick.step) {
            Step.BOOK -> books(context, theme)
            Step.CHAPTER -> chapters(context, theme)
            Step.VERSE -> verses(context, theme)
        }
        shown = next
        shownStep = pick.step
        shownChapter = pick.chapter
        padBottom(next, pick.step)
        body.addView(next, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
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

    /** Keeps the bottom of [step]'s view clear of the navigation bar, and in the verses of the Add button. */
    private fun padBottom(view: View, step: Step?) {
        val theme = theme()
        val edge = theme.dp(Metrics.SCREEN_EDGE)
        val bottom = if (step == Step.VERSE) theme.dp(Metrics.BUTTON_HEIGHT) + 2 * edge else edge
        view.setPadding(view.paddingLeft, view.paddingTop, view.paddingRight, bottom + bar)
    }

    private fun books(context: Context, theme: Theme): View {
        val column = stepColumn(context)
        column.addView(translationRow(context, theme))
        val grid = PickerGrid(context, theme.dp(MAX_CELL))
        cells = (0 until Address.BOOK_COUNT).map { book ->
            PickerCell(context, theme, clock, BookTitles.short(book, language), BookTitles.long(book, language)) {
                move(pick.withBook(book), FORWARD)
            }.also(grid::addView)
        }
        column.addView(grid, gridParams(theme, Metrics.SPACE_L))
        return column
    }

    /** The translations and own text in one row that scrolls sideways; another one renames the books at once. */
    private fun translationRow(context: Context, theme: Theme): View {
        val edge = theme.dp(Metrics.SCREEN_EDGE)
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(edge, 0, edge, 0)
        }
        val names = translations.map { it.id to it.name } + (OwnText.ID to context.getString(R.string.own_text))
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

    private fun chapters(context: Context, theme: Theme): View {
        val book = pick.book ?: 0
        val column = stepColumn(context)
        column.addView(overline(context, theme, context.getString(R.string.address_picker_chapter)), edged(theme))
        val grid = PickerGrid(context, theme.dp(MAX_CELL))
        cells = (1..numbering.chapterCount(book)).map { chapter ->
            PickerCell(context, theme, clock, "$chapter", "$chapter") { move(pick.withChapter(chapter), FORWARD) }
                .also(grid::addView)
        }
        column.addView(grid, gridParams(theme, Metrics.SPACE_S))
        return column
    }

    private fun verses(context: Context, theme: Theme): View {
        val book = pick.book ?: 0
        val chapter = pick.chapter ?: 1
        val column = stepColumn(context)
        column.addView(
            overline(context, theme, context.getString(R.string.address_picker_verses_of, chapter)),
            edged(theme),
        )
        val status = Label(context, theme, TextStyle.CAPTION, theme.palette.textSecond)
        this.status = status
        column.addView(status, edged(theme).apply { topMargin = theme.dp(Metrics.SPACE_XS) })
        val grid = PickerGrid(context, theme.dp(MAX_CELL))
        cells = (1..numbering.lastVerse(book, chapter)).map { verse ->
            PickerCell(context, theme, clock, "$verse", "$verse") { move(pick.tap(verse), STILL) }
                .also(grid::addView)
        }
        column.addView(grid, gridParams(theme, Metrics.SPACE_S))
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

    /** Shows what [pick] is now: the title, the marks, the line under the verses and the Add button. */
    private fun refresh() {
        val context = body?.context ?: return
        val book = pick.book
        val address = pick.address
        val tooLong = pick.tooLong(numbering)
        title?.text = when {
            book == null -> context.getString(R.string.address_picker_title)
            address != null -> address.format(language)
            pick.chapter != null -> "${BookTitles.long(book, language)} ${pick.chapter}"
            else -> BookTitles.long(book, language)
        }
        subtitle?.text = if (translationId == OwnText.ID) {
            context.getString(R.string.own_text)
        } else {
            translations.firstOrNull { it.id == translationId }?.name.orEmpty()
        }
        subtitle?.visibility = if (book == null) View.GONE else View.VISIBLE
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
        val addButton = addButton ?: return
        if (address != null) addButton.text = context.getString(R.string.address_picker_add, address.format(language))
        addButton.isEnabled = address != null && !tooLong
        val target = if (address != null) 1f else 0f
        addShown?.let { if (it.target != target) it.animateTo(target, Motion.MOVE) }
    }

    private fun stepColumn(context: Context) = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

    private fun overline(context: Context, theme: Theme, text: String) =
        Label(context, theme, TextStyle.OVERLINE, theme.palette.accent).apply { this.text = text }

    private fun edged(theme: Theme) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
    ).apply {
        val edge = theme.dp(Metrics.SCREEN_EDGE)
        setMargins(edge, 0, edge, 0)
    }

    /** The grid takes the room the step leaves, its cells reaching half the screen's edge from the sides. */
    private fun gridParams(theme: Theme, topDp: Int) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f,
    ).apply {
        val half = theme.dp(Metrics.SCREEN_EDGE) / 2
        setMargins(half, theme.dp(topDp), half, 0)
    }

    override fun save(out: Bundle) {
        out.putString(TRANSLATION, translationId)
        out.putInt(BOOK, pick.book ?: NONE)
        out.putInt(CHAPTER, pick.chapter ?: NONE)
        out.putIntArray(START, pick.start?.let { intArrayOf(it.first, it.second) })
        out.putIntArray(END, pick.end?.let { intArrayOf(it.first, it.second) })
    }

    companion object {
        private const val TOP = 48
        private const val TRANSLATION_ROW = 1

        /** The largest a cell grows, in dp, when few of them share the room. */
        private const val MAX_CELL = 62

        /** How far the leaving step drifts, as a share of the width. */
        private const val DRIFT = 0.3f

        private const val FORWARD = 1
        private const val BACKWARD = -1
        private const val STILL = 0

        private const val TRANSLATION = "translation"
        private const val BOOK = "book"
        private const val CHAPTER = "chapter"
        private const val START = "start"
        private const val END = "end"
        private const val NONE = -1

        /** The translation a saved picker had chosen; null when none was saved. */
        fun translationId(state: Bundle): String? = state.getString(TRANSLATION)

        /** The pick a saved picker had come to, not yet checked against any numbering. */
        fun pick(state: Bundle): AddressPick {
            fun verse(key: String) = state.getIntArray(key)?.takeIf { it.size == 2 }?.let { it[0] to it[1] }
            return AddressPick(
                book = state.getInt(BOOK, NONE).takeIf { it != NONE },
                chapter = state.getInt(CHAPTER, NONE).takeIf { it != NONE },
                start = verse(START),
                end = verse(END),
            )
        }
    }
}
