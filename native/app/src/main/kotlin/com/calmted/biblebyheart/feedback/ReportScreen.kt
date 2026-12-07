package com.calmted.biblebyheart.feedback

import android.content.Context
import android.os.Bundle
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.ui.kit.ActionColumn
import com.calmted.biblebyheart.ui.kit.Button
import com.calmted.biblebyheart.ui.kit.Input
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * The report form the bug opens: a line on what goes with a report, a field for what went wrong
 * or what the person wishes for, and Send. Send hands the text and the screen the form was opened
 * [from] to [keep], which keeps it on the phone and sends it when it can; once it is kept, the
 * form gives way to a thank-you whose button [close]s the screen. A report not kept says so and
 * the text stays, to send again. [sent] builds the screen as the thank-you, as it was left.
 */
class ReportScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    val from: String,
    sent: Boolean,
    private val keep: (text: String, from: String, onKept: (Result<Unit>) -> Unit) -> Unit,
    val close: () -> Unit,
) : Screen() {
    /** The report is kept: the thank-you is shown. */
    var sent: Boolean = sent
        private set

    /** Send was pressed and the report is being kept, so it is kept once. */
    private var keeping = false

    private var parts: List<View> = emptyList()
    private var scroll: ActionColumn? = null
    private var input: Input? = null
    private var sendButton: Button? = null
    private var notKept: Label? = null

    /** Sends [text] as the report, unless it holds nothing or one is already on its way. */
    fun send(text: String) {
        if (keeping || sent || text.isBlank()) return
        keeping = true
        notKept?.visibility = View.GONE
        updateSend()
        keep(fitted(text), from) { kept ->
            keeping = false
            if (kept.isSuccess) {
                sent = true
                scroll?.let(::showThanks)
            } else {
                notKept?.visibility = View.VISIBLE
                updateSend()
            }
        }
    }

    /** [text] trimmed and cut to what the API takes, never between the two halves of a character such as an emoji. */
    private fun fitted(text: String): String {
        val cut = text.trim().take(Report.TEXT_MAX)
        return if (cut.isNotEmpty() && cut.last().isHighSurrogate()) cut.dropLast(1) else cut
    }

    override fun save(out: Bundle) {
        out.putString(FROM, from)
        out.putBoolean(SENT, sent)
    }

    override fun createView(context: Context): View {
        val theme = theme()
        val scroll = ActionColumn(context, theme, roomOnTop = true).apply { id = SCROLL }
        this.scroll = scroll
        if (sent) showThanks(scroll) else showForm(scroll)
        // With the keyboard up, Send is scrolled into sight above it.
        scroll.onBottomChanged = {
            if (input?.hasFocus() == true) scroll.post { scroll.scrollTo(0, scroll.getChildAt(0)?.height ?: 0) }
        }
        return scroll
    }

    override fun parts(): List<View> = parts

    private fun showForm(column: ActionColumn) {
        val context = column.context
        val theme = theme()
        column.clear()
        column.addContent(Label(context, theme, TextStyle.TITLE).apply { setText(R.string.report_title) })
        column.addContent(
            Label(context, theme, TextStyle.BODY, theme.palette.textSecond).apply { setText(R.string.report_intro) },
            Metrics.SPACE_S,
        )
        val input = Input(context, theme).apply {
            // An id lets the platform keep the typed text when the screen is built again.
            id = TEXT
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            gravity = Gravity.TOP or Gravity.START
            minLines = INPUT_LINES
            filters = arrayOf(InputFilter.LengthFilter(Report.TEXT_MAX))
            setHint(R.string.report_hint)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) = updateSend()
            })
        }
        this.input = input
        column.addContent(input, Metrics.SPACE_XL)
        val notKept = Label(context, theme, TextStyle.BODY, theme.palette.attention).apply {
            setText(R.string.report_not_kept)
            visibility = View.GONE
        }
        this.notKept = notKept
        column.addContent(notKept, Metrics.SPACE_M)
        val sendButton = Button(context, theme, clock).apply {
            setText(R.string.report_send)
            setOnClickListener { send(input.text.toString()) }
        }
        this.sendButton = sendButton
        column.addAction(sendButton, ActionColumn.FIRST_ACTION_SPACE)
        updateSend()
        parts = column.parts()
    }

    private fun showThanks(column: ActionColumn) {
        val context = column.context
        val theme = theme()
        input = null
        sendButton = null
        notKept = null
        column.clear()
        column.addContent(Label(context, theme, TextStyle.TITLE).apply { setText(R.string.report_thanks_title) })
        column.addContent(
            Label(context, theme, TextStyle.BODY, theme.palette.textSecond).apply { setText(R.string.report_thanks) },
            Metrics.SPACE_S,
        )
        column.addAction(
            Button(context, theme, clock).apply {
                setText(R.string.report_back)
                setOnClickListener { close() }
            },
            ActionColumn.FIRST_ACTION_SPACE,
        )
        parts = column.parts()
    }

    private fun updateSend() {
        val text = input?.text ?: return
        sendButton?.isEnabled = !keeping && text.isNotBlank()
    }

    companion object {
        /** The field's height in lines before the person types, room for a few sentences. */
        private const val INPUT_LINES = 5

        private const val FROM = "from"
        private const val SENT = "sent"
        private const val SCROLL = 1
        private const val TEXT = 2

        /** The screen named in a report when the saved state does not name one. */
        private const val UNKNOWN_SCREEN = "unknown"

        /** The screen the form was opened from, as saved by [save]. */
        fun from(state: Bundle): String = state.getString(FROM) ?: UNKNOWN_SCREEN

        fun sent(state: Bundle): Boolean = state.getBoolean(SENT)
    }
}
