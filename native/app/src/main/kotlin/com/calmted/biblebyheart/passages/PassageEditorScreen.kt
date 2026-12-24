package com.calmted.biblebyheart.passages

import android.content.Context
import android.graphics.Rect
import android.os.Bundle
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.SpannableString
import android.text.Spanned
import android.text.TextUtils
import android.text.TextWatcher
import android.text.style.BackgroundColorSpan
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.Tag
import com.calmted.biblebyheart.feedback.ReportButton
import com.calmted.biblebyheart.onboarding.ChosenPassage
import com.calmted.biblebyheart.stats.dateOf
import com.calmted.biblebyheart.stats.dayLabel
import com.calmted.biblebyheart.stats.duration
import com.calmted.biblebyheart.text.PassageText
import com.calmted.biblebyheart.text.Typeable
import com.calmted.biblebyheart.training.RepeatEvery
import com.calmted.biblebyheart.translations.EsvCredit
import com.calmted.biblebyheart.translations.OwnText
import com.calmted.biblebyheart.translations.ShippedTranslations
import com.calmted.biblebyheart.translations.TextRequests
import com.calmted.biblebyheart.translations.TextWait
import com.calmted.biblebyheart.translations.TranslationNames
import com.calmted.biblebyheart.translations.TranslationText
import com.calmted.biblebyheart.ui.art.MinusIcon
import com.calmted.biblebyheart.ui.art.PlusIcon
import com.calmted.biblebyheart.ui.kit.BottomBackdrop
import com.calmted.biblebyheart.ui.kit.BottomInset
import com.calmted.biblebyheart.ui.kit.Button
import com.calmted.biblebyheart.ui.kit.Card
import com.calmted.biblebyheart.ui.kit.Chip
import com.calmted.biblebyheart.ui.kit.ChipFlow
import com.calmted.biblebyheart.ui.kit.ConfirmDialog
import com.calmted.biblebyheart.ui.kit.IconButton
import com.calmted.biblebyheart.ui.kit.Input
import com.calmted.biblebyheart.ui.kit.Fold
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.kit.esvCreditLink
import com.calmted.biblebyheart.ui.kit.ScrollPosition
import com.calmted.biblebyheart.ui.kit.SystemBars
import com.calmted.biblebyheart.ui.kit.TextLink
import com.calmted.biblebyheart.ui.kit.TopInset
import com.calmted.biblebyheart.ui.kit.openKeyboard
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme
import com.calmted.biblebyheart.ui.theme.blend
import java.time.LocalDate
import java.time.ZoneId

/**
 * A new passage before it is added: its [address] as the title, in the language of the
 * translation [translationId], whose name is a chip under it; both open the address picker
 * through [changeAddress], the title at the address, the chip at the books with the translations. The text comes by itself from [texts] and reads as scripture in a card;
 * while it is on its way, or when the translation has none for the address, the card says so.
 * Edit at the card's corner turns the text into a field, with Done and a button that puts the
 * translation's text back, asking first, once the text was changed by hand; the passage keeps the
 * changed text, and another address or translation asks first before it drops it. An ESV
 * passage keeps no text of its own, so its text is not changed by hand.
 * Own text ([OwnText]) has no text to come: its field opens empty as soon as its address is
 * there, and its book names follow [interfaceLanguage].
 * Under the text, the saved tags [loadTags] hands over are chips: the passage's filled, with a ×
 * that takes one off, the others plain, put on with a tap; "+ New tag" opens a field for a new
 * one, which is made only when the passage is saved.
 * The button at the bottom, in thumb reach, says what it adds and hands the passage to [save]
 * once the text is there; [done] runs once it is saved. The bug runs [report].
 *
 * With no address yet, the title asks for one.
 *
 * A saved passage comes from [load], which hands over null when it is no longer there; the editor
 * then [leave]s. Under its tags, the five levels as round steps: one it has earned is picked with a
 * tap, and the level earned and not yet taken is offered beside the heading ("Level 3 is ready").
 * Its changes are kept only by Save in the header, which hands the passage to [save]
 * too; with nothing changed, Save only leaves. While something is changed, back asks first whether
 * to discard it. Its bottom button runs [train], once a level picked and not yet saved is kept by
 * [saveLevel]; the other changes wait for Save.
 * Above the levels, how many days it is repeated every, with − and +, and the day it comes next.
 * What its history tells comes from [loadAbout], read again each time the editor is shown: the
 * words that slip most softly marked in the text, the address it is often mixed up with under it,
 * and "About this passage" after the levels. No count of errors is shown.
 * At the end, Archive puts it in the archive, or takes it out, kept by Save like the other
 * changes; while it is archived, Delete asks first and then hands it to [delete], and [done] runs
 * once it is deleted.
 * Above them, "Join with…" opens a [JoinSheet] over the other passages [loadJoinChoices] hands over,
 * read again each time the editor is shown; [join] joins the two into a new passage and opens it.
 * It waits while the editor holds changes not yet saved, as joining takes the passages as saved.
 */
class PassageEditorScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    private val interfaceLanguage: BookNameLanguage,
    translationId: String,
    address: Address?,
    edited: EditedText,
    tags: TagChoice,
    private val texts: TextRequests,
    private val loadTags: (onLoaded: (Result<List<Tag>>) -> Unit) -> Unit,
    private val changeAddress: (translationId: String, address: Address?) -> Unit,
    /** [opened] is the saved passage as the editor read it, null for a new one. */
    private val save: (
        opened: Passage?, translationId: String, chosen: ChosenPassage, tags: TagChoice, level: PassageLevel?, repeatEveryDays: Int?,
        onSaved: (Result<Unit>) -> Unit,
    ) -> Unit,
    private val done: () -> Unit,
    val report: () -> Unit,
    /** The saved passage's id; null for a new passage. */
    val passageId: String? = null,
    /** The level a saved passage's editor had picked when it is built again; null to take the saved one. */
    level: PassageLevel? = null,
    /** How many days a saved passage's editor had it repeated every when it is built again with its changes; null for not repeated. */
    repeatEveryDays: Int? = null,
    private val load: (onLoaded: (Result<Passage?>) -> Unit) -> Unit = {},
    private val loadAbout: (onLoaded: (Result<PassageAbout?>) -> Unit) -> Unit = {},
    val train: () -> Unit = {},
    private val saveLevel: (level: PassageLevel, onSaved: (Result<Unit>) -> Unit) -> Unit = { _, onSaved -> onSaved(Result.success(Unit)) },
    private val leave: () -> Unit = {},
    private val delete: (onDeleted: () -> Unit) -> Unit = {},
    private val loadJoinChoices: (onLoaded: (Result<List<ListedPassage>>) -> Unit) -> Unit = {},
    private val join: (otherId: String, onJoined: (Result<Passage?>) -> Unit) -> Unit = { _, _ -> },
    restoredScrollY: Int = 0,
) : Screen() {
    private val scrollPosition = ScrollPosition(restoredScrollY)

    /** The passage's translation, one of [ShippedTranslations.ALL] or [OwnText.ID]. */
    var translationId: String = translationId
        private set

    var address: Address? = address
        private set

    /** The translation's text and the text changed by hand. */
    var edited: EditedText = edited
        private set

    /** The tags the passage gets. */
    var tags: TagChoice = tags
        private set

    /**
     * The level a saved passage is trained at: the pick it was built again with until the passage is
     * read, then the level shown. Null for a new passage.
     */
    var level: PassageLevel? = level
        private set

    /** How many days a saved passage is repeated every; null for not repeated. */
    var repeatEveryDays: Int? = repeatEveryDays
        private set

    /** The saved passage as it is stored, null until it is read and for a new passage. */
    private var saved: Passage? = null

    /** What the saved passage's history tells, null until it is read. */
    private var about: PassageAbout? = null
    private var aboutLoads = 0

    /** The history the About block was last built from. */
    private var aboutShown: PassageAbout? = null

    /** The saved tags, null until they are read. */
    private var savedTags: List<Tag>? = null

    private var waiting: TextWait? = null

    /** The translation has no text for the address, so none will come. */
    private var missing = false
    private var saving = false

    private var parts: List<View> = emptyList()
    private var title: Label? = null
    private var chip: Chip? = null
    private var scripture: Label? = null
    private var card: View? = null

    /** Under a long text cut short: the whole text opens with a tap on the card. */
    private var moreNote: Label? = null

    /** The person opened the whole text; until then a long text shows its first [COLLAPSED_LINES] lines. */
    private var textOpen = false
    private var editLink: TextLink? = null
    private var field: Input? = null
    private var fieldBlock: View? = null
    private var putBack: Chip? = null
    private var changedNote: Fold? = null
    private var untypeableNote: Label? = null
    private var untypeableFold: Fold? = null
    private var putBackDialog: ConfirmDialog? = null
    private var dropDialog: ConfirmDialog? = null
    private var discardDialog: ConfirmDialog? = null
    private var saveLink: TextLink? = null

    /** An address and translation the picker handed back, waiting for the view to ask whether to drop the typed text. */
    private var pendingPick: Pick? = null
    private var root: FrameLayout? = null
    private var addButton: Button? = null
    private var backdrop: BottomBackdrop? = null
    private var tagsBlock: Fold? = null
    private var tagFlow: ChipFlow? = null
    private var tagField: Input? = null
    private var tagFieldFold: Fold? = null
    private var mixedUpNote: Label? = null
    private var mixedUpFold: Fold? = null
    private var esvFold: Fold? = null
    private var repeatBlock: Fold? = null
    private var repeatShown: Label? = null
    private var repeatNext: Label? = null
    private var repeatNextFold: Fold? = null
    private var aboutBlock: LinearLayout? = null
    private var aboutFold: Fold? = null
    private var levelBlock: Fold? = null
    private var levelSteps: LevelSteps? = null
    private var readyChip: Chip? = null
    private var archiveBlock: Fold? = null
    private var archiveButton: Button? = null
    private var deleteButton: Button? = null
    private var deleteDialog: ConfirmDialog? = null
    private var joinButton: Button? = null
    private var joinFold: Fold? = null

    /** The passage is on the page, a saved one once it is read: from then on its parts open and close, moving. */
    private var filled = passageId == null
    private var joinSheet: JoinSheet? = null

    /** The passages this one can be joined with, null until they are read. */
    private var joinChoices: List<ListedPassage>? = null
    private var joinLoads = 0

    private val language: BookNameLanguage
        get() = TranslationNames.language(translationId, interfaceLanguage)

    /** The text is typed, never fetched: own text. */
    private val typed: Boolean
        get() = TranslationNames.typed(translationId)

    private val ownText: Boolean
        get() = translationId == OwnText.ID

    override fun parts(): List<View> = parts

    override fun createView(context: Context): View {
        val theme = theme()
        val p = theme.palette
        val edge = theme.dp(Metrics.SCREEN_EDGE)

        val title = Label(context, theme, TextStyle.TITLE).apply {
            isClickable = true
            isFocusable = true
            setOnClickListener { openAddress() }
        }
        this.title = title
        val saveLink = if (passageId == null) {
            null
        } else {
            TextLink(context, theme, clock).apply {
                setText(R.string.passage_editor_save)
                setOnClickListener { add() }
            }
        }
        this.saveLink = saveLink
        val titleRow = ReportButton.titleRow(context, theme, clock, title, report, listOfNotNull(saveLink))
        val chip = Chip(context, theme, clock).apply {
            contentDescription = context.getString(R.string.passage_editor_change_translation)
            setOnClickListener { openTranslations() }
        }
        this.chip = chip
        val scripture = Label(context, theme, TextStyle.SCRIPTURE).apply { ellipsize = TextUtils.TruncateAt.END }
        this.scripture = scripture
        val moreNote = Label(context, theme, TextStyle.CAPTION_STRONG, p.accent).apply {
            setText(R.string.passage_editor_whole_text)
            visibility = View.GONE
        }
        this.moreNote = moreNote
        val editLink = TextLink(context, theme, clock).apply {
            setText(R.string.passage_editor_edit)
            setOnClickListener { openField() }
        }
        this.editLink = editLink
        val card = Card(context, theme).apply {
            addView(editLink, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                gravity = Gravity.END
                // The link's room for a finger reaches into the card's padding instead of adding to it.
                topMargin = -theme.dp(TextLink.ROOM)
            })
            addView(scripture)
            addView(moreNote, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = theme.dp(Metrics.SPACE_S) })
            setOnClickListener { toggleText() }
            isClickable = false
        }
        this.card = card
        val mixedUpNote = Label(context, theme, TextStyle.CAPTION, p.textSecond)
        this.mixedUpNote = mixedUpNote
        val mixedUpFold = fold(mixedUpNote, Metrics.SPACE_S)
        this.mixedUpFold = mixedUpFold
        val esvFold = fold(inline(esvCreditLink(context, theme, clock)), 0)
        this.esvFold = esvFold
        val fieldBlock = fieldBlock(context, theme)
        this.fieldBlock = fieldBlock
        // A screen built again with its field open shows the text it had; own text is typed at once.
        if (edited.editing) {
            val typeNow = typed && edited.text.isNullOrEmpty()
            fill(edited.text.orEmpty())
            if (typeNow) field?.openKeyboard()
        }

        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(edge, theme.dp(TopInset.GAP), edge, 0)
            addView(titleRow)
            addView(chip, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = theme.dp(Metrics.SPACE_L) })
            addView(card, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = theme.dp(Metrics.SPACE_XL) })
            addView(esvFold)
            addView(mixedUpFold)
            addView(fieldBlock, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = theme.dp(Metrics.SPACE_XL) })
        }
        val aboutBlock = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        this.aboutBlock = aboutBlock
        val blocks = listOf(
            tagsBlock(context, theme), repeatBlock(context, theme), levelBlock(context, theme), aboutBlock, archiveBlock(context, theme),
        ).map { fold(it, Metrics.SPACE_XXL) }
        blocks.forEach(column::addView)
        tagsBlock = blocks[0]
        repeatBlock = blocks[1]
        levelBlock = blocks[2]
        aboutFold = blocks[3]
        archiveBlock = blocks[4]
        parts = listOf(titleRow, chip, card, esvFold, mixedUpFold, fieldBlock) + blocks
        val scroll = ScrollView(context).apply {
            id = SCROLL_ID
            clipToPadding = false
            isFillViewport = true
            addView(column)
        }
        scrollPosition.attach(scroll)

        val addButton = Button(context, theme, clock).apply {
            setOnClickListener { if (passageId == null) add() else trainPicked() }
        }
        this.addButton = addButton
        val addParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM,
        ).apply { setMargins(edge, 0, edge, theme.dp(BottomInset.GAP)) }
        val backdrop = BottomBackdrop(context, theme)
        this.backdrop = backdrop
        val root = FrameLayout(context)
        this.root = root
        val scrollParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        root.apply {
            setBackgroundColor(p.background)
            addView(scroll, scrollParams)
            addView(backdrop, backdrop.frameParams())
            addView(addButton, addParams)
        }
        // The window reaches under the navigation bar and the keyboard from Android 15 on: the button
        // sits above the bar, and the end of the screen scrolls clear of the button. With the keyboard
        // up, the button stays under it and the scroll ends above it, so the focused field is scrolled
        // into sight as in a window the keyboard resizes. The scroll starts below the status bar.
        val gap = theme.dp(BottomInset.GAP)
        SystemBars.follow(root) { top, bar, keyboard ->
            if (scrollParams.topMargin != top) {
                scrollParams.topMargin = top
                scroll.layoutParams = scrollParams
            }
            addParams.bottomMargin = gap + bar
            addButton.layoutParams = addParams
            backdrop.fit(addParams.bottomMargin)
            if (scrollParams.bottomMargin != keyboard) {
                scrollParams.bottomMargin = keyboard
                scroll.layoutParams = scrollParams
                if (keyboard > 0) scroll.post { showTagField() }
            }
            val end = if (keyboard > 0) gap else gap + bar + theme.dp(Metrics.BUTTON_HEIGHT) + edge
            column.setPadding(edge, theme.dp(TopInset.GAP), edge, end)
        }
        // Training it from here and coming back changes what its history tells: read it each time the screen is shown.
        root.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) {
                reloadAbout()
                reloadJoinChoices()
            }
            override fun onViewDetachedFromWindow(view: View) {}
        })
        refresh()
        renderTags()
        askDrop()
        loadTags { loaded ->
            savedTags = loaded.getOrElse { error ->
                Log.e(LOG_TAG, "Tags not loaded", error)
                emptyList()
            }
            renderTags()
            refreshArchive()
        }
        scrollPosition.restoreAfterRows()
        refresh()
        askText()
        if (passageId != null) load(::opened)
        return root
    }

    /** [content] as a part of the page that opens and closes, closed at first, [gapDp] under what is above it. */
    private fun fold(content: View, gapDp: Int) = Fold(content.context, clock, content, theme().dp(gapDp), open = false)

    /** [link] as wide as its words, so a tap beside them does nothing. */
    private fun inline(link: View) = FrameLayout(link.context).apply {
        addView(link, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT))
    }

    /** Opens or closes a part of the page; one that comes with the passage itself stands there at once. */
    private fun Fold.turn(open: Boolean) = show(open, still = !filled)

    /**
     * The saved passage was read: the editor opens with it, unless it was built again with the
     * changes it had, which stay. A passage no longer there, or not read, closes the editor.
     */
    private fun opened(loaded: Result<Passage?>) {
        val passage = loaded.getOrElse { error ->
            Log.e(LOG_TAG, "Passage not loaded", error)
            null
        }
        if (passage == null) return leave()
        saved = passage
        // A level built again with the screen stays only while the history still allows it.
        level = level?.takeIf { it <= passage.maxLevel } ?: passage.level
        if (address == null) {
            val edit = SavedPassageEdit.of(passage)
            translationId = edit.translationId
            address = edit.address
            edited = edit.edited
            tags = edit.tags
            repeatEveryDays = edit.repeatEveryDays
            askText()
            renderTags()
        }
        refresh()
        filled = true
    }

    /** Something differs from the saved passage, a tag typed and not yet put on too, so leaving without Save loses it. */
    val changed: Boolean
        get() {
            val saved = saved ?: return false
            val address = address ?: return false
            val typingTag = tagFieldFold?.isOpen == true && !tagField?.text.isNullOrBlank()
            return typingTag || SavedPassageEdit(translationId, address, edited, tags, level ?: saved.level, repeatEveryDays).differsFrom(saved)
        }

    /** The dialogs the editor may show, the last one on top. */
    private val dialogs: List<ConfirmDialog>
        get() = listOfNotNull(putBackDialog, dropDialog, discardDialog, deleteDialog).filter { it.isAttachedToWindow && !it.isClosing }

    /** The join sheet while it is open. */
    private val openJoinSheet: JoinSheet?
        get() = joinSheet?.takeIf { it.isAttachedToWindow && !it.isClosing }

    /** Back closes a question or the join sheet that is open, and asks before changes to a saved passage are lost. */
    override val canStepBack: Boolean
        get() = !saving && (dialogs.isNotEmpty() || openJoinSheet != null || (changed && root != null))

    override fun stepBack() {
        val open = dialogs.lastOrNull()
        if (open != null) return open.close()
        openJoinSheet?.let { return it.stepBack() }
        val root = root ?: return
        discardDialog = ConfirmDialog(
            root.context, theme(), clock, R.string.passage_editor_discard_title, R.string.passage_editor_discard_text,
            R.string.passage_editor_discard_confirm, Button.Kind.PRIMARY,
        ) { leave() }.also { it.showIn(root) }
    }

    /** The heading with the level ready to take, and the five steps under it. */
    private fun levelBlock(context: Context, theme: Theme): View {
        val heading = Label(context, theme, TextStyle.OVERLINE, theme.palette.textSecond).apply {
            setText(R.string.passage_editor_level)
        }
        val ready = Chip(context, theme, clock).apply {
            isSelected = true
            setOnClickListener { saved?.let { saved -> SavedPassageEdit.ready(saved, level ?: saved.level)?.let(::pickLevel) } }
        }
        readyChip = ready
        val headingRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(heading, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(ready)
        }
        val steps = LevelSteps(context, theme, clock, onPick = ::pickLevel)
        levelSteps = steps
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(headingRow)
            addView(steps, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = theme.dp(Metrics.SPACE_M) })
        }
    }

    /** Trains the saved passage at [picked] once it is saved, when its history has earned that level. */
    fun pickLevel(picked: PassageLevel) {
        val saved = saved ?: return
        if (saving || picked !in SavedPassageEdit.pickable(saved)) return
        level = picked
        refreshLevel()
    }

    /** The steps and the level ready to take, for a saved passage once it is read. */
    private fun refreshLevel() {
        val block = levelBlock ?: return
        val saved = saved
        val level = level
        block.turn(saved != null && level != null && address != null)
        if (saved == null || level == null) return
        levelSteps?.show(level, saved.maxLevel, SavedPassageEdit.ready(saved, level))
        readyChip?.let { chip ->
            val ready = SavedPassageEdit.ready(saved, level)
            // The chip keeps its room once taken, so the steps under it stay where the finger is.
            chip.visibility = if (ready != null) View.VISIBLE else View.INVISIBLE
            if (ready != null) {
                chip.text = chip.context.getString(R.string.passage_editor_level_ready, ready.number)
                chip.contentDescription = chip.context.getString(R.string.passage_editor_level_take, ready.number)
            }
        }
    }

    /** The heading, the repeat between − and +, and the day it comes next under it. */
    private fun repeatBlock(context: Context, theme: Theme): View {
        val heading = Label(context, theme, TextStyle.OVERLINE, theme.palette.textSecond).apply {
            setText(R.string.passage_editor_repeat)
        }
        val shown = Label(context, theme, TextStyle.BODY_STRONG).apply { gravity = Gravity.CENTER }
        repeatShown = shown
        val accent = theme.palette.accent
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(IconButton(context, theme, clock, MinusIcon.of(accent), R.string.passage_editor_repeat_fewer) {
                changeRepeat(RepeatEvery.fewer(repeatEveryDays))
            })
            addView(shown, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(IconButton(context, theme, clock, PlusIcon.of(accent), R.string.passage_editor_repeat_more) {
                changeRepeat(RepeatEvery.more(repeatEveryDays))
            })
        }
        val next = Label(context, theme, TextStyle.CAPTION, theme.palette.textSecond).apply { gravity = Gravity.CENTER }
        repeatNext = next
        val nextFold = fold(next, 0)
        repeatNextFold = nextFold
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(heading)
            addView(row, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = theme.dp(Metrics.SPACE_S) })
            addView(nextFold)
        }
    }

    /** Repeats the saved passage every [days] days once it is saved, or not at all when null. */
    fun changeRepeat(days: Int?) {
        if (saving || saved == null) return
        repeatEveryDays = days
        refreshRepeat()
    }

    /** The repeat as the editor has it, and the day it comes next once the history is read. */
    private fun refreshRepeat() {
        val block = repeatBlock ?: return
        val context = block.context
        block.turn(saved != null && address != null)
        val days = repeatEveryDays
        repeatShown?.text = when (days) {
            null -> context.getString(R.string.passage_editor_repeat_off)
            1 -> context.getString(R.string.passage_editor_repeat_daily)
            else -> context.resources.getQuantityString(R.plurals.passage_editor_repeat_every, days, days)
        }
        val about = about
        val next = repeatNext ?: return
        repeatNextFold?.turn(days != null && about != null)
        if (days == null || about == null) return
        val today = LocalDate.now()
        val day = RepeatEvery.nextDay(days, about.lastTrainedDay, today)
        val shown = if (day == today) context.getString(R.string.passage_editor_repeat_today) else dayLabel(day, today, locale(context))
        next.text = context.getString(R.string.passage_editor_repeat_next, shown)
    }

    /** Reads again what the saved passage's history tells; an answer to an earlier read is dropped. */
    private fun reloadAbout() {
        if (passageId == null) return
        val load = ++aboutLoads
        loadAbout { loaded ->
            if (load != aboutLoads) return@loadAbout
            about = loaded.getOrElse { error ->
                Log.e(LOG_TAG, "History of the passage not read", error)
                null
            }
            refresh()
        }
    }

    /**
     * Whether [text] is the one the history's word marks count in: the saved passage's address and
     * translation, and its stored text unchanged (an ESV passage stores none).
     */
    private fun showsSavedText(text: String): Boolean {
        val saved = saved ?: return false
        return address == saved.address && OwnText.storedId(translationId) == saved.translationId &&
            (saved.text.isEmpty() || text == saved.text)
    }

    /** [text] with the words that slip most softly marked, while it is the text they slipped in. */
    private fun marked(text: String): CharSequence {
        val slipping = about?.slipping.orEmpty()
        if (slipping.isEmpty() || !showsSavedText(text)) return text
        val p = theme().palette
        val spanned = SpannableString(text)
        PassageText.wordRanges(text).forEachIndexed { index, range ->
            if (index in slipping) {
                spanned.setSpan(
                    BackgroundColorSpan(blend(p.background, p.accent, MARK)), range.first, range.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                )
            }
        }
        return spanned
    }

    /** "Often mixed up with …" under the card, while it shows the saved passage's address. */
    private fun refreshMixedUp() {
        val note = mixedUpNote ?: return
        val other = about?.oftenMixedUpWith?.takeIf { saved?.address == address && !edited.editing }
        mixedUpFold?.turn(other != null)
        if (other != null) note.text = note.context.getString(R.string.passage_editor_mixed_up, other.format(language))
    }

    /** About this passage: when it was added and last trained, how often and how long, when each level was reached. */
    private fun refreshAbout() {
        val block = aboutBlock ?: return
        val about = about
        aboutFold?.turn(about != null && saved != null && address != null)
        if (about == null || about === aboutShown) return
        aboutShown = about
        val context = block.context
        val theme = theme()
        val today = LocalDate.now()
        val locale = locale(context)
        fun shown(day: LocalDate) = dayLabel(day, today, locale)
        val lines = buildList {
            add(context.getString(R.string.passage_editor_added, shown(dateOf(about.addedAt, ZoneId.systemDefault()))))
            val last = about.lastTrainedDay
            if (last == null) {
                add(context.getString(R.string.passage_editor_not_trained))
            } else {
                add(context.getString(R.string.passage_editor_last_trained, shown(last)))
                add(context.resources.getQuantityString(
                    R.plurals.passage_editor_trained, about.sessions, about.sessions, context.resources.duration(about.timeMs),
                ))
            }
            about.levelsReached.forEach { (level, day) -> add(context.getString(R.string.passage_editor_level_reached, level.number, shown(day))) }
        }
        block.removeAllViews()
        block.addView(Label(context, theme, TextStyle.OVERLINE, theme.palette.textSecond).apply { setText(R.string.passage_editor_about) })
        lines.forEach { line ->
            block.addView(Label(context, theme, TextStyle.BODY).apply { text = line }, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = theme.dp(Metrics.SPACE_S) })
        }
    }

    private fun locale(context: Context) = context.resources.configuration.locales[0]

    /** Archive, or taking out of the archive, and beside it Delete while the passage is archived. */
    private fun archiveBlock(context: Context, theme: Theme): View {
        val archive = Button(context, theme, clock, Button.Kind.SECONDARY).apply {
            setOnClickListener { switchArchive() }
        }
        archiveButton = archive
        val delete = Button(context, theme, clock, Button.Kind.DANGER).apply {
            setText(R.string.passage_swipe_delete)
            setOnClickListener { askDelete() }
        }
        deleteButton = delete
        val join = Button(context, theme, clock, Button.Kind.SECONDARY).apply {
            setText(R.string.passage_join)
            setOnClickListener { openJoin() }
        }
        joinButton = join
        val joinFold = fold(join, 0)
        this.joinFold = joinFold
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(archive, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(delete, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = theme.dp(Metrics.SPACE_M)
            })
        }
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(joinFold)
            addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = theme.dp(Metrics.SPACE_M)
            })
        }
    }

    /** Reads again the passages this one can be joined with. */
    private fun reloadJoinChoices() {
        if (passageId == null) return
        val load = ++joinLoads
        loadJoinChoices { loaded ->
            if (load != joinLoads) return@loadJoinChoices
            joinChoices = loaded.getOrElse { error ->
                Log.e(LOG_TAG, "Passages to join with not read", error)
                null
            }
            refreshArchive()
        }
    }

    /** Opens the join sheet over the passages this one can be joined with; one at a time. */
    fun openJoin() {
        val root = root ?: return
        val saved = saved ?: return
        val choices = joinChoices?.takeIf { it.isNotEmpty() } ?: return
        if (saving || changed || openJoinSheet != null) return
        val first = TranslationNames.title(saved.address, saved.translationId, interfaceLanguage)
        joinSheet = JoinSheet(
            root.context, theme(), clock, first,
            choices.map { other ->
                JoinSheet.Choice(
                    other.id, other.title, JoinSheet.preview(other.text),
                    TranslationNames.title(saved.address.spanWith(other.address), saved.translationId, interfaceLanguage),
                )
            },
        ) { otherId -> joinNow(otherId) }.also { it.showIn(root) }
    }

    /** Joins this passage and [otherId] through [join], which opens the passage they become. */
    fun joinNow(otherId: String) {
        if (saving || saved == null) return
        saving = true
        refresh()
        join(otherId) { result ->
            saving = false
            val joined = result.getOrElse { error ->
                Log.e(LOG_TAG, "Passages not joined", error)
                null
            }
            addButton?.context?.let { context ->
                val title = joined?.let { TranslationNames.title(it.address, it.translationId, interfaceLanguage) }
                val said = if (title == null) context.getString(R.string.passage_join_failed) else context.getString(R.string.passage_joined, title)
                Toast.makeText(context, said, Toast.LENGTH_LONG).show()
            }
            refresh()
            reloadJoinChoices()
        }
    }

    /** Whether the passage is archived as the editor shows it; false until the tags are read. */
    val archived: Boolean
        get() = savedTags?.let(tags::archived) == true

    /**
     * Runs [train] for the saved passage, at the level picked: one that differs from the saved level
     * is kept by [saveLevel] first, as training reads the stored one. One save at a time.
     */
    fun trainPicked() {
        val saved = saved ?: return
        if (saving) return
        val picked = level?.takeIf { it != saved.level } ?: return train()
        saving = true
        refresh()
        saveLevel(picked) { result ->
            saving = false
            result.fold(
                onSuccess = {
                    this.saved = SavedPassageEdit.leveled(saved, picked)
                    refreshLevel()
                    refresh()
                    train()
                },
                onFailure = { error ->
                    Log.e(LOG_TAG, "Level not saved", error)
                    addButton?.let { Toast.makeText(it.context, R.string.passage_editor_not_saved, Toast.LENGTH_LONG).show() }
                    refresh()
                },
            )
        }
    }

    /** Puts the passage in the archive, or takes it out, once Save keeps it; known only once the tags are read. */
    fun switchArchive() {
        val savedTags = savedTags ?: return
        if (saving || saved == null) return
        tags = tags.archivedAs(!archived, savedTags)
        refreshArchive()
    }

    /** Asks before deleting the archived passage; one question at a time. */
    private fun askDelete() {
        val root = root ?: return
        if (saving || !archived) return
        if (deleteDialog?.let { it.isAttachedToWindow && !it.isClosing } == true) return
        deleteDialog = ConfirmDialog(
            root.context, theme(), clock, R.string.passage_delete_title, R.string.passage_delete_text,
            R.string.passage_swipe_delete, Button.Kind.DANGER,
        ) { deleteNow() }.also { it.showIn(root) }
    }

    /** Hands the archived passage to [delete], and runs [done] once it is gone. */
    fun deleteNow() {
        if (saving || !archived) return
        saving = true
        refresh()
        delete {
            saving = false
            done()
        }
    }

    /** Archive or its way back, and Delete while archived, for a saved passage once it and the tags are read. */
    private fun refreshArchive() {
        val block = archiveBlock ?: return
        val shown = saved != null && savedTags != null && address != null
        block.turn(shown)
        val archived = archived
        archiveButton?.apply {
            setText(if (archived) R.string.passage_swipe_unarchive else R.string.passage_swipe_archive)
            isEnabled = !saving
        }
        deleteButton?.apply {
            // Delete keeps its room while hidden, so Archive stays where the finger is.
            visibility = if (archived) View.VISIBLE else View.INVISIBLE
            isEnabled = !saving
        }
        joinFold?.turn(!joinChoices.isNullOrEmpty())
        joinButton?.isEnabled = !saving && !changed
    }

    /** The heading, the tag chips, and the field a new tag is typed in, closed until "+ New tag" opens it. */
    private fun tagsBlock(context: Context, theme: Theme): View {
        val heading = Label(context, theme, TextStyle.OVERLINE, theme.palette.textSecond).apply {
            setText(R.string.passage_editor_tags)
        }
        val flow = ChipFlow(context, theme.dp(Metrics.SPACE_S))
        tagFlow = flow
        val field = Input(context, theme).apply {
            setHint(R.string.passage_editor_new_tag_hint)
            filters = arrayOf(InputFilter.LengthFilter(TagChoice.MAX_NAME))
            imeOptions = EditorInfo.IME_ACTION_DONE
            setOnEditorActionListener { _, _, _ ->
                newTag()
                true
            }
        }
        tagField = field
        val fieldFold = fold(field, Metrics.SPACE_M)
        tagFieldFold = fieldFold
        fun below(space: Int) = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { topMargin = theme.dp(space) }
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(heading)
            addView(flow, below(Metrics.SPACE_M))
            addView(fieldFold)
        }
    }

    /** Builds the tag chips again from [tags]: the order stays, so a tapped chip stays where it is. */
    private fun renderTags() {
        val flow = tagFlow ?: return
        val context = flow.context
        val theme = theme()
        flow.removeAllViews()
        tags.offered(savedTags.orEmpty()).forEach { offered ->
            flow.addView(Chip(context, theme, clock).apply {
                isSelected = offered.chosen
                text = if (offered.chosen) context.getString(R.string.passage_editor_tag_on, offered.name) else offered.name
                contentDescription = context.getString(
                    if (offered.chosen) R.string.passage_editor_tag_take_off else R.string.passage_editor_tag_put_on, offered.name,
                )
                setOnClickListener { switchTag(offered) }
            })
        }
        if (tagFieldFold?.isOpen != true) {
            flow.addView(Chip(context, theme, clock).apply {
                setText(R.string.passage_editor_new_tag)
                setOnClickListener { openNewTag() }
            })
        }
    }

    /** Puts the tag [offered] on the passage, or takes it off. */
    fun switchTag(offered: TagChoice.Offered) {
        if (saving) return
        tags = if (offered.id != null) tags.switched(offered.id) else tags.dropped(offered.name)
        renderTags()
    }

    /** Opens the field for a new tag, with the keyboard. */
    fun openNewTag() {
        val field = tagField ?: return
        if (saving) return
        // The keyboard may be up before the field is wholly open.
        tagFieldFold?.show(true, onEnd = ::showTagField)
        field.requestFocus()
        field.context.getSystemService(InputMethodManager::class.java)?.showSoftInput(field, 0)
        renderTags()
    }

    /**
     * Scrolls the open new-tag field fully into sight, with a screen edge of room under it. Not
     * immediate on purpose: the scroll's own move to the focused field may still be running, and
     * only a smooth scroll takes its place instead of being overrun by it.
     */
    private fun showTagField() {
        val field = tagField ?: return
        if (!field.hasFocus()) return
        val room = theme().dp(Metrics.SCREEN_EDGE)
        field.requestRectangleOnScreen(Rect(0, 0, field.width, field.height + room), false)
    }

    /** Puts the tag typed in the field on the passage and closes the field; an empty field only closes. */
    private fun newTag() {
        val field = tagField ?: return
        tags = tags.typed(field.text?.toString().orEmpty(), savedTags.orEmpty())
        field.setText("")
        field.clearFocus()
        field.context.getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(field.windowToken, 0)
        tagFieldFold?.turn(false)
        renderTags()
    }

    /** The text as a field, with Done, the button that puts the translation's text back, and a note that it was changed by hand. */
    private fun fieldBlock(context: Context, theme: Theme): View {
        val field = Input(context, theme, TextStyle.SCRIPTURE_INPUT).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            isSingleLine = false
            minLines = FIELD_LINES
            gravity = Gravity.TOP or Gravity.START
            setHint(R.string.passage_editor_text_hint)
            addTextChangedListener(object : TextWatcher {
                /** True while the twins are put in, whose own changes come back through this watcher. */
                private var folding = false

                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    if (s == null || folding) return
                    folding = true
                    putInTwins(s)
                    folding = false
                    typed(s.toString())
                }
            })
        }
        this.field = field
        val untypeableNote = Label(context, theme, TextStyle.CAPTION, theme.palette.textSecond)
        this.untypeableNote = untypeableNote
        val untypeableFold = fold(untypeableNote, Metrics.SPACE_S)
        this.untypeableFold = untypeableFold
        val putBack = Chip(context, theme, clock).apply { setOnClickListener { askPutBack() } }
        this.putBack = putBack
        val done = Chip(context, theme, clock).apply {
            setText(R.string.passage_editor_done)
            isSelected = true
            setOnClickListener { closeField() }
        }
        val actions = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(putBack)
            addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))
            addView(done)
        }
        val changedNote = fold(
            Label(context, theme, TextStyle.CAPTION, theme.palette.textSecond).apply { setText(R.string.passage_editor_changed) },
            Metrics.SPACE_S,
        )
        this.changedNote = changedNote
        fun below() = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { topMargin = theme.dp(Metrics.SPACE_S) }
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(field)
            addView(untypeableFold)
            addView(actions, below())
            addView(changedNote)
        }
    }

    /** Whether the text can be changed by hand: an ESV passage keeps no text of its own. */
    private val editable: Boolean
        get() = translationId != TranslationText.ESV

    /** Opens the text as a field, with the keyboard, once the text has come or none will. */
    fun openField() {
        if (saving || !editable || edited.editing || (edited.fetched == null && !missing && !typed)) return
        edited = edited.open()
        fill(edited.text.orEmpty())
        field?.openKeyboard()
        refresh()
    }

    /** Done: the field closes into the card, keeping what it holds. */
    fun closeField() {
        if (!edited.editing) return
        field?.let { field ->
            field.clearFocus()
            field.context.getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(field.windowToken, 0)
        }
        edited = edited.done()
        refresh()
    }

    /**
     * Turns each character of [text] that has a typeable twin into it, in place, so the cursor
     * stays where the person left it. From the end, so an index ahead is not moved by a twin
     * longer than its character.
     */
    private fun putInTwins(text: Editable) {
        for (index in text.length - 1 downTo 0) {
            val twin = Typeable.twin(text[index]) ?: continue
            text.replace(index, index + 1, twin)
        }
    }

    private fun typed(field: String) {
        if (!edited.editing) return
        val wasChanged = edited.canPutBack
        edited = edited.typed(field)
        // Only what depends on the text; the field already shows the rest.
        if (wasChanged != edited.canPutBack) refresh() else showUntypeable()
        refreshButtons()
    }

    /**
     * Points out, under the open field, the characters of the text no keyboard of its language
     * types; own text has no language of its own, so the one that types the most of it counts.
     */
    private fun showUntypeable() {
        val note = untypeableNote ?: return
        val text = edited.text.orEmpty()
        val untypeable = when {
            !edited.editing -> emptyList()
            typed -> Typeable.untypeableInAny(text, listOf(language) + BookNameLanguage.entries)
            else -> Typeable.untypeable(text, language)
        }
        untypeableFold?.turn(untypeable.isNotEmpty())
        if (untypeable.isNotEmpty()) {
            note.text = note.context.getString(R.string.passage_editor_untypeable, untypeable.joinToString("  ", transform = Typeable::shown))
        }
    }

    /** Puts the translation's text back into the field, after asking: a hand change is lost. */
    private fun askPutBack() {
        val root = root ?: return
        if (!edited.canPutBack) return
        if (putBackDialog?.let { it.isAttachedToWindow && !it.isClosing } == true) return
        putBackDialog = ConfirmDialog(
            root.context, theme(), clock, R.string.passage_editor_put_back_title, R.string.passage_editor_changes_lost,
            R.string.passage_editor_put_back_confirm, Button.Kind.PRIMARY,
        ) { putBack() }.also { it.showIn(root) }
    }

    /** Puts the translation's text back, in the field while it is open. */
    fun putBack() {
        if (!edited.canPutBack) return
        edited = edited.putBack()
        if (edited.editing) fill(edited.text.orEmpty())
        refresh()
    }

    /** Puts [text] into the field, the cursor at its end. */
    private fun fill(text: String) {
        val field = field ?: return
        field.setText(text)
        field.setSelection(field.length())
    }

    /** Opens the address picker at the passage's translation and address. */
    fun openAddress() {
        if (!saving) changeAddress(translationId, address)
    }

    /**
     * Opens the address picker at its books, where the translations are offered: another
     * translation numbers its verses its own way, so the address is picked again in it.
     */
    fun openTranslations() {
        if (!saving) changeAddress(translationId, null)
    }

    /**
     * Takes the passage to [address] in [translationId], as the address picker hands them back; the text
     * comes again. Text typed by hand does not fit another address or translation, so then it asks first.
     */
    fun pick(translationId: String, address: Address) {
        if (translationId == this.translationId && address == this.address) {
            pendingPick = null
            closeDropDialog()
            return
        }
        if (!edited.typedByHand) {
            move(translationId, address)
            return
        }
        pendingPick = Pick(translationId, address)
        askDrop()
    }

    /** Asks whether to drop the text typed by hand for the pick waiting, once the view is there to ask in. */
    private fun askDrop() {
        val root = root ?: return
        val pick = pendingPick ?: return
        // The dialog holds the pick: once it is closed without Drop, nothing waits any more.
        pendingPick = null
        closeDropDialog()
        dropDialog = ConfirmDialog(
            root.context, theme(), clock, R.string.passage_editor_drop_title, R.string.passage_editor_changes_lost,
            R.string.passage_editor_drop_confirm, Button.Kind.PRIMARY,
        ) { move(pick.translationId, pick.address) }.also { it.showIn(root) }
    }

    private fun closeDropDialog() {
        dropDialog?.takeIf { it.isAttachedToWindow && !it.isClosing }?.close()
    }

    /** Drops the text typed by hand and takes the passage to the pick waiting for the view to ask. */
    fun drop() {
        val pick = pendingPick ?: return
        pendingPick = null
        move(pick.translationId, pick.address)
    }

    private fun move(translationId: String, address: Address) {
        this.translationId = translationId
        this.address = address
        // Another address or translation is another text: a hand change to the last one does not fit it.
        if (edited.editing) closeField()
        edited = EditedText()
        textOpen = false
        askText()
        if (typed) openField() else refresh()
    }

    /** Hands the passage to [save] once its text is there, a saved one only when it changed; one save at a time. */
    fun add() {
        val address = address ?: return
        if (passageId != null && saved == null) return
        // An ESV passage's own text is only what the person typed: fetched ESV text is never saved as
        // own text. A saved ESV passage keeps no text, so its other changes are saved while its text has not come.
        val text = if (translationId == TranslationText.ESV) {
            edited.own?.takeIf { it.isNotBlank() } ?: "".takeIf { saved != null || edited.ready }
        } else {
            edited.text?.takeIf { edited.ready }
        } ?: return
        if (saving) return
        if (edited.editing) closeField()
        // A tag typed and not yet put on with the keyboard's Done goes with the passage too.
        if (tagFieldFold?.isOpen == true) newTag()
        if (saved != null && !changed) return leave()
        saving = true
        refresh()
        save(saved, translationId, ChosenPassage(address, text), tags, level, repeatEveryDays) { result ->
            saving = false
            result.fold(
                onSuccess = { done() },
                onFailure = { error ->
                    Log.e(LOG_TAG, "Passage not saved", error)
                    addButton?.let { Toast.makeText(it.context, R.string.passage_editor_not_saved, Toast.LENGTH_LONG).show() }
                    refresh()
                },
            )
        }
    }

    /** Asks for the text of the address, once the view is there to show it; the answer to an earlier ask is dropped. */
    private fun askText() {
        waiting?.cancel()
        waiting = null
        missing = false
        if (scripture == null || typed) return
        val address = address ?: return
        waiting = texts.ask(
            translationId, address,
            onMissing = {
                missing = true
                refresh()
            },
        ) { arrived ->
            edited = edited.arrived(arrived)
            if (edited.editing && edited.own == null) fill(edited.fetched.orEmpty())
            refresh()
        }
        if (waiting == null) missing = true
    }

    private fun refresh() {
        val title = title ?: return
        val context = title.context
        val theme = theme()
        val address = address
        // A saved passage on its way has an address, so its title does not ask for one meanwhile.
        title.text = address?.format(language) ?: if (passageId != null) "" else context.getString(R.string.passage_choose_address)
        title.contentDescription = address?.let { context.getString(R.string.passage_editor_change_address, it.format(language)) }
        chip?.text = if (ownText) context.getString(R.string.own_text) else TranslationNames.of(translationId).orEmpty()
        val edited = edited
        val text = edited.text?.takeIf { edited.ready }
        scripture?.let { label ->
            val style = if (text != null) TextStyle.SCRIPTURE else TextStyle.BODY
            val color = if (text != null) theme.palette.text else theme.palette.textSecond
            theme.style(label, style, color)
            label.maxLines = if (textOpen || text == null) Int.MAX_VALUE else COLLAPSED_LINES
            label.text = text?.let(::marked) ?: when {
                address == null -> ""
                edited.text != null || typed -> context.getString(R.string.passage_editor_text_hint)
                missing -> context.getString(R.string.passage_editor_text_missing)
                else -> context.getString(R.string.passage_editor_text_coming)
            }
        }
        scripture?.let { label -> label.post { refreshCut(label) } }
        val editing = address != null && edited.editing
        card?.visibility = if (address != null && !editing) View.VISIBLE else View.GONE
        esvFold?.turn(text != null && !editing && EsvCredit.due(listOf(translationId)))
        tagsBlock?.turn(address != null)
        fieldBlock?.visibility = if (editing) View.VISIBLE else View.GONE
        editLink?.visibility = if (editable && (edited.fetched != null || missing || typed)) View.VISIBLE else View.GONE
        putBack?.let { chip ->
            chip.visibility = if (edited.canPutBack) View.VISIBLE else View.GONE
            chip.text = context.getString(R.string.passage_editor_put_back, TranslationNames.of(translationId).orEmpty())
        }
        // Own text has no translation's text it was changed from; a saved text is known to be changed
        // only once the translation's has come.
        val changedByHand = edited.own != null && !typed &&(passageId == null || edited.fetched != null)
        changedNote?.turn(changedByHand)
        showUntypeable()
        refreshMixedUp()
        refreshRepeat()
        refreshLevel()
        refreshAbout()
        refreshArchive()
        refreshButtons()
    }

    /** The note under a text longer than its first lines, and the tap on the card that opens and folds it, once the text is laid out. */
    private fun refreshCut(label: Label) {
        val layout = label.layout
        val lines = label.lineCount
        val cut = !textOpen && layout != null && lines > 0 && layout.getEllipsisCount(lines - 1) > 0
        val long = cut || (textOpen && lines > COLLAPSED_LINES)
        moreNote?.apply {
            setText(if (textOpen) R.string.passage_editor_collapse_text else R.string.passage_editor_whole_text)
            visibility = if (long) View.VISIBLE else View.GONE
        }
        card?.isClickable = long
    }

    /** Shows the whole of a long text, or folds it back to its first lines. */
    private fun toggleText() {
        textOpen = !textOpen
        refresh()
    }

    /** The bottom button and Save, which follow the text, the address and whether a save is under way. */
    private fun refreshButtons() {
        val context = title?.context ?: return
        val address = address
        val text = edited.text?.takeIf { edited.ready }
        addButton?.let { button ->
            button.visibility = if (address != null) View.VISIBLE else View.INVISIBLE
            backdrop?.visibility = button.visibility
            if (passageId == null) {
                button.text = address?.let { context.getString(R.string.passage_editor_add, it.format(language)) }
                button.isEnabled = text != null && !saving
            } else {
                button.setText(R.string.passage_train)
                button.isEnabled = saved != null && !saving
            }
        }
        saveLink?.let { link ->
            link.isEnabled = saved != null && !saving && (text != null || translationId == TranslationText.ESV)
            link.alpha = if (link.isEnabled) 1f else DISABLED_ALPHA
        }
    }

    override fun save(out: Bundle) {
        out.putString(PASSAGE_ID, passageId)
        out.putString(TRANSLATION, translationId)
        out.putIntArray(ADDRESS, address?.numbers())
        out.putString(OWN_TEXT, edited.own)
        out.putBoolean(EDITING, edited.editing)
        saveTags(out, tags)
        out.putInt(LEVEL, level?.number ?: NONE)
        out.putInt(REPEAT, repeatEveryDays ?: NONE)
        scrollPosition.save(out)
    }

    private data class Pick(val translationId: String, val address: Address)

    companion object {
        private const val LOG_TAG = "PassageEditor"
        private const val SCROLL_ID = 1

        private const val PASSAGE_ID = "passageId"
        private const val TRANSLATION = "translation"
        private const val ADDRESS = "address"
        private const val OWN_TEXT = "ownText"
        private const val EDITING = "editing"
        private const val TAG_IDS = "tagIds"
        private const val NEW_TAGS = "newTags"
        private const val ARCHIVE = "archive"
        private const val LEVEL = "level"
        private const val REPEAT = "repeatEveryDays"
        private const val MARK = 0.3f
        private const val NONE = -1
        private const val FIELD_LINES = 5

        /** The lines a long text shows until it is opened: enough to read it, few enough that what is under it stays in reach. */
        private const val COLLAPSED_LINES = 8
        private const val DISABLED_ALPHA = 0.4f

        /** The saved passage a saved editor had open; null for a new passage. */
        fun passageId(state: Bundle): String? = state.getString(PASSAGE_ID)

        /**
         * The text a saved editor had changed by hand, and whether its field was open; the
         * translation's text comes again.
         */
        fun edited(state: Bundle): EditedText =
            EditedText(own = state.getString(OWN_TEXT), editing = state.getBoolean(EDITING))

        /** Writes [tags] for the reader of tags below; other screens keep a passage's tags in the same way. */
        fun saveTags(out: Bundle, tags: TagChoice) {
            out.putStringArrayList(TAG_IDS, ArrayList(tags.chosenIds))
            out.putStringArrayList(NEW_TAGS, ArrayList(tags.newNames))
            out.putInt(ARCHIVE, when (tags.archive) { null -> NONE; false -> 0; true -> 1 })
        }

        /** The tags a saved editor had chosen, the archive among them, or [saveTags] wrote. */
        fun tags(state: Bundle): TagChoice = TagChoice(
            chosenIds = state.getStringArrayList(TAG_IDS).orEmpty(),
            newNames = state.getStringArrayList(NEW_TAGS).orEmpty(),
            archive = when (state.getInt(ARCHIVE, NONE)) {
                0 -> false
                1 -> true
                else -> null
            },
        )

        /** The level a saved editor had picked; null when it had none. */
        fun level(state: Bundle): PassageLevel? = PassageLevel.of(state.getInt(LEVEL, NONE))

        /** How many days a saved editor had the passage repeated every; null for not repeated. */
        fun repeatEveryDays(state: Bundle): Int? = state.getInt(REPEAT, NONE).takeIf { it > 0 }

        /** The translation a saved editor had; null when none was saved. */
        fun translationId(state: Bundle): String? = state.getString(TRANSLATION)

        /** The address a saved editor had; null when it had none or what was saved does not make one. */
        fun address(state: Bundle): Address? = Address.ofNumbers(state.getIntArray(ADDRESS))
    }
}
