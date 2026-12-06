package com.calmted.biblebyheart.passages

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
import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.feedback.ReportButton
import com.calmted.biblebyheart.onboarding.ChosenPassage
import com.calmted.biblebyheart.translations.ShippedTranslations
import com.calmted.biblebyheart.translations.TextRequests
import com.calmted.biblebyheart.ui.kit.Button
import com.calmted.biblebyheart.ui.kit.Card
import com.calmted.biblebyheart.ui.kit.Chip
import com.calmted.biblebyheart.ui.kit.Label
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

    /** The passage's text once it has come; null while it is on its way. */
    var text: String? = null
        private set

    private var waiting: TextRequests.Waiting? = null

    /** The translation has no text for the address, so none will come. */
    private var missing = false
    private var saving = false

    private var parts: List<View> = emptyList()
    private var title: Label? = null
    private var chip: Chip? = null
    private var scripture: Label? = null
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
        val card = Card(context, theme).apply { addView(scripture) }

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
        }
        parts = listOf(titleRow, chip, card)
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
        val root = FrameLayout(context).apply {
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
        text = null
        askText()
        refresh()
    }

    /** Hands the passage to [save] once its text is there; one save at a time. */
    fun add() {
        val address = address ?: return
        val text = text ?: return
        if (saving) return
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
            text = arrived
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
        val text = text
        scripture?.let { label ->
            val style = if (text != null) TextStyle.SCRIPTURE else TextStyle.BODY
            val color = if (text != null) theme.palette.text else theme.palette.textSecond
            theme.style(label, style, color)
            label.text = text ?: when {
                address == null -> ""
                missing -> context.getString(R.string.passage_editor_text_missing)
                else -> context.getString(R.string.passage_editor_text_coming)
            }
        }
        (scripture?.parent as? View)?.visibility = if (address != null) View.VISIBLE else View.GONE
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
    }

    companion object {
        private const val LOG_TAG = "PassageEditor"
        private const val TOP = 48
        private const val SCROLL_ID = 1

        private const val TRANSLATION = "translation"
        private const val ADDRESS = "address"
        private const val NONE = -1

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
