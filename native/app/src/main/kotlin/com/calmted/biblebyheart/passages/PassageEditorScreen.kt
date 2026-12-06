package com.calmted.biblebyheart.passages

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.feedback.ReportButton
import com.calmted.biblebyheart.onboarding.ChosenPassage
import com.calmted.biblebyheart.translations.ShippedTranslations
import com.calmted.biblebyheart.translations.TextRequests
import com.calmted.biblebyheart.translations.TranslationText
import com.calmted.biblebyheart.ui.kit.Button
import com.calmted.biblebyheart.ui.kit.Card
import com.calmted.biblebyheart.ui.kit.Chip
import com.calmted.biblebyheart.ui.kit.ConfirmDialog
import com.calmted.biblebyheart.ui.kit.Input
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.kit.TextLink
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * A new passage before it is added: its [address] as the title, in the language of the
 * translation [translationId], whose name is a chip under it; both open the address picker
 * through [changeAddress], the title at the address, the chip at the books with the translations. The text comes by itself from [texts] and reads as scripture in a card;
 * while it is on its way, or when the translation has none for the address, the card says so.
 * Edit at the card's corner turns the text into a field, with Done and a button that puts the
 * translation's text back, asking first, once the text was changed by hand; the passage keeps the
 * changed text. An ESV passage keeps no text of its own, so its text is not changed by hand.
 * The button at the bottom, in thumb reach, says what it adds and hands the passage to [save]
 * once the text is there; [added] runs once it is saved. The bug runs [report].
 *
 * With no address yet, the title asks for one.
 */
class PassageEditorScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    translationId: String,
    address: Address?,
    edited: EditedText,
    private val texts: TextRequests,
    private val changeAddress: (translationId: String, address: Address?) -> Unit,
    private val save: (translationId: String, chosen: List<ChosenPassage>, onSaved: (Result<Unit>) -> Unit) -> Unit,
    private val added: () -> Unit,
    val report: () -> Unit,
) : Screen() {
    /** The passage's translation, one of [ShippedTranslations.ALL]. */
    var translationId: String = translationId
        private set

    var address: Address? = address
        private set

    /** The translation's text and the text changed by hand. */
    var edited: EditedText = edited
        private set

    private var waiting: TextRequests.Waiting? = null

    /** The translation has no text for the address, so none will come. */
    private var missing = false
    private var saving = false

    private var parts: List<View> = emptyList()
    private var title: Label? = null
    private var chip: Chip? = null
    private var scripture: Label? = null
    private var card: View? = null
    private var editLink: TextLink? = null
    private var field: Input? = null
    private var fieldBlock: View? = null
    private var putBack: Chip? = null
    private var changedNote: Label? = null
    private var putBackDialog: ConfirmDialog? = null
    private var root: FrameLayout? = null
    private var addButton: Button? = null

    private val language: BookNameLanguage
        get() = ShippedTranslations.of(translationId)?.language ?: BookNameLanguage.ENGLISH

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
        val titleRow = ReportButton.titleRow(context, theme, clock, title, report)
        val chip = Chip(context, theme, clock).apply {
            contentDescription = context.getString(R.string.passage_editor_change_translation)
            setOnClickListener { openTranslations() }
        }
        this.chip = chip
        val scripture = Label(context, theme, TextStyle.SCRIPTURE)
        this.scripture = scripture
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
        }
        this.card = card
        val fieldBlock = fieldBlock(context, theme)
        this.fieldBlock = fieldBlock
        // A screen built again with its field open shows the text it had.
        if (edited.editing) fill(edited.text.orEmpty())

        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(edge, theme.dp(TOP), edge, 0)
            addView(titleRow)
            addView(chip, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = theme.dp(Metrics.SPACE_S) })
            addView(card, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = theme.dp(Metrics.SPACE_XL) })
            addView(fieldBlock, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = theme.dp(Metrics.SPACE_XL) })
        }
        parts = listOf(titleRow, chip, card, fieldBlock)
        val scroll = ScrollView(context).apply {
            id = SCROLL_ID
            clipToPadding = false
            addView(column)
        }

        val addButton = Button(context, theme, clock).apply { setOnClickListener { add() } }
        this.addButton = addButton
        val addParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM,
        ).apply { setMargins(edge, 0, edge, edge) }
        val root = FrameLayout(context)
        this.root = root
        root.apply {
            setBackgroundColor(p.background)
            addView(scroll, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
            addView(addButton, addParams)
        }
        // The window reaches under the navigation bar from Android 15 on: the button sits above it,
        // and the end of the text scrolls clear of the button.
        root.setOnApplyWindowInsetsListener { _, insets ->
            val bar = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                insets.getInsets(WindowInsets.Type.navigationBars()).bottom
            } else {
                0
            }
            addParams.bottomMargin = edge + bar
            addButton.layoutParams = addParams
            column.setPadding(edge, theme.dp(TOP), edge, edge + bar + theme.dp(Metrics.BUTTON_HEIGHT) + edge)
            insets
        }
        // The navigator adds the screen after the window handed out its insets: ask for them again.
        root.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) = view.requestApplyInsets()
            override fun onViewDetachedFromWindow(view: View) {}
        })
        askText()
        refresh()
        return root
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
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) = typed(s?.toString().orEmpty())
            })
        }
        this.field = field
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
        val changedNote = Label(context, theme, TextStyle.CAPTION, theme.palette.textSecond).apply {
            setText(R.string.passage_editor_changed)
        }
        this.changedNote = changedNote
        fun below() = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { topMargin = theme.dp(Metrics.SPACE_S) }
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(field)
            addView(actions, below())
            addView(changedNote, below())
        }
    }

    /** Whether the text can be changed by hand: an ESV passage keeps no text of its own. */
    private val editable: Boolean
        get() = translationId != TranslationText.ESV

    /** Opens the text as a field, with the keyboard, once the text has come or none will. */
    fun openField() {
        if (saving || !editable || edited.editing || (edited.fetched == null && !missing)) return
        edited = edited.open()
        fill(edited.text.orEmpty())
        field?.let { field ->
            field.requestFocus()
            field.context.getSystemService(InputMethodManager::class.java)?.showSoftInput(field, 0)
        }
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

    private fun typed(field: String) {
        if (!edited.editing) return
        val wasChanged = edited.canPutBack
        edited = edited.typed(field)
        // Only what depends on whether the text was changed by hand; the field already shows the rest.
        if (wasChanged != edited.canPutBack) refresh()
        addButton?.isEnabled = edited.ready && !saving
    }

    /** Puts the translation's text back into the field, after asking: a hand change is lost. */
    private fun askPutBack() {
        val root = root ?: return
        if (!edited.canPutBack) return
        if (putBackDialog?.let { it.isAttachedToWindow && !it.isClosing } == true) return
        putBackDialog = ConfirmDialog(
            root.context, theme(), clock, R.string.passage_editor_put_back_title, R.string.passage_editor_put_back_text,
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

    /** Takes the passage to [address] in [translationId], as the address picker hands them back; the text comes again. */
    fun pick(translationId: String, address: Address) {
        if (translationId == this.translationId && address == this.address) return
        this.translationId = translationId
        this.address = address
        // Another address or translation is another text: a hand change to the last one does not fit it.
        if (edited.editing) closeField()
        edited = EditedText()
        askText()
        refresh()
    }

    /** Hands the passage to [save] once its text is there; one save at a time. */
    fun add() {
        val address = address ?: return
        val text = edited.text?.takeIf { edited.ready } ?: return
        if (saving) return
        if (edited.editing) closeField()
        saving = true
        refresh()
        save(translationId, listOf(ChosenPassage(address, text))) { saved ->
            saving = false
            saved.fold(
                onSuccess = { added() },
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
        if (scripture == null) return
        val address = address ?: return
        missing = false
        waiting = texts.ask(
            translationId, address,
            onMissing = {
                missing = true
                refresh()
            },
        ) { arrived ->
            edited = edited.arrived(arrived)
            if (edited.editing && edited.own == null) fill(arrived)
            refresh()
        }
        if (waiting == null) missing = true
    }

    private fun refresh() {
        val title = title ?: return
        val context = title.context
        val theme = theme()
        val address = address
        title.text = address?.format(language) ?: context.getString(R.string.passage_choose_address)
        title.contentDescription = address?.let { context.getString(R.string.passage_editor_change_address, it.format(language)) }
        chip?.text = ShippedTranslations.of(translationId)?.name.orEmpty()
        val edited = edited
        val text = edited.text?.takeIf { edited.ready }
        scripture?.let { label ->
            val style = if (text != null) TextStyle.SCRIPTURE else TextStyle.BODY
            val color = if (text != null) theme.palette.text else theme.palette.textSecond
            theme.style(label, style, color)
            label.text = text ?: when {
                address == null -> ""
                edited.text != null -> context.getString(R.string.passage_editor_text_hint)
                missing -> context.getString(R.string.passage_editor_text_missing)
                else -> context.getString(R.string.passage_editor_text_coming)
            }
        }
        val editing = address != null && edited.editing
        card?.visibility = if (address != null && !editing) View.VISIBLE else View.GONE
        fieldBlock?.visibility = if (editing) View.VISIBLE else View.GONE
        editLink?.visibility = if (editable && (edited.fetched != null || missing)) View.VISIBLE else View.GONE
        putBack?.let { chip ->
            chip.visibility = if (edited.canPutBack) View.VISIBLE else View.GONE
            chip.text = context.getString(R.string.passage_editor_put_back, ShippedTranslations.of(translationId)?.name.orEmpty())
        }
        changedNote?.visibility = if (edited.own != null) View.VISIBLE else View.GONE
        addButton?.let { button ->
            button.visibility = if (address != null) View.VISIBLE else View.INVISIBLE
            button.text = address?.let { context.getString(R.string.passage_editor_add, it.format(language)) }
            button.isEnabled = text != null && !saving
        }
    }

    override fun save(out: Bundle) {
        out.putString(TRANSLATION, translationId)
        out.putIntArray(ADDRESS, address?.let {
            intArrayOf(it.book, it.startChapter, it.startVerse, it.endChapter ?: NONE, it.endVerse ?: NONE)
        })
        out.putString(OWN_TEXT, edited.own)
        out.putBoolean(EDITING, edited.editing)
    }

    companion object {
        private const val LOG_TAG = "PassageEditor"
        private const val TOP = 48
        private const val SCROLL_ID = 1

        private const val TRANSLATION = "translation"
        private const val ADDRESS = "address"
        private const val OWN_TEXT = "ownText"
        private const val EDITING = "editing"
        private const val NONE = -1
        private const val FIELD_LINES = 5

        /**
         * The text a saved editor had changed by hand, and whether its field was open; the
         * translation's text comes again.
         */
        fun edited(state: Bundle): EditedText =
            EditedText(own = state.getString(OWN_TEXT), editing = state.getBoolean(EDITING))

        /** The translation a saved editor had; null when none was saved. */
        fun translationId(state: Bundle): String? = state.getString(TRANSLATION)

        /** The address a saved editor had; null when it had none or what was saved does not make one. */
        fun address(state: Bundle): Address? {
            val saved = state.getIntArray(ADDRESS)?.takeIf { it.size == 5 } ?: return null
            return runCatching {
                Address(
                    book = saved[0],
                    startChapter = saved[1],
                    startVerse = saved[2],
                    endChapter = saved[3].takeIf { it != NONE },
                    endVerse = saved[4].takeIf { it != NONE },
                )
            }.getOrNull()
        }
    }
}
