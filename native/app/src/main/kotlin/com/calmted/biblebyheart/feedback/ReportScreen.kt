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
import com.calmted.biblebyheart.ui.art.ReportWolf
import com.calmted.biblebyheart.ui.kit.ActionColumn
import com.calmted.biblebyheart.ui.kit.Button
import com.calmted.biblebyheart.ui.kit.Input
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.kit.ScrollPosition
import com.calmted.biblebyheart.ui.kit.TextLink
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * The report form the bug opens: a line on what goes with a report, a field for what went wrong
 * or what the person wishes for, and Send. Under the field a link turns on a field for an email
 * to reply to; it is off until the person taps it, and the email goes only while it is on. Send
 * hands the text, the email and the screen the form was opened [from] to [keep], which keeps it
 * on the phone and sends it when it can; once it is kept, the form gives way to a thank-you whose
 * button [close]s the screen. A report not kept says so and the text stays, to send again. [sent]
 * builds the screen as the thank-you, as it was left, and [replyOn] with the email field shown.
 */
class ReportScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    val from: String,
    sent: Boolean,
    replyOn: Boolean,
    private val keep: (text: String, email: String?, from: String, onKept: (Result<Unit>) -> Unit) -> Unit,
    val close: () -> Unit,
    restoredScrollY: Int = 0,
) : Screen() {
    private val scrollPosition = ScrollPosition(restoredScrollY)

    /** The report is kept: the thank-you is shown. */
    var sent: Boolean = sent
        private set

    /** The person asked for a reply: the email field is shown and its email goes with the report. */
    var replyOn: Boolean = replyOn
        private set

    /** Send was pressed and the report is being kept, so it is kept once. */
    private var keeping = false

    private var parts: List<View> = emptyList()
    private var scroll: ActionColumn? = null
    private var input: Input? = null
    private var replyLink: TextLink? = null
    private var emailInput: Input? = null
    private var emailNote: Label? = null
    private var sendButton: Button? = null
    private var notKept: Label? = null

    /**
     * Sends [text] as the report, with [email] for a reply when the person gave one, unless the
     * text holds nothing, the email is not one the API takes, or a report is already on its way.
     */
    fun send(text: String, email: String? = null) {
        val replyTo = email?.trim()
        if (keeping || sent || text.isBlank() || (replyTo != null && !Report.isEmail(replyTo))) return
        keeping = true
        notKept?.visibility = View.GONE
        updateSend()
        keep(fitted(text), replyTo, from) { kept ->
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

    /** Shows or hides the email field; while it is hidden no email goes with the report. */
    fun setReply(on: Boolean) {
        if (on == replyOn || sent) return
        replyOn = on
        showReply()
        if (on) emailInput?.requestFocus() else input?.requestFocus()
        updateSend()
    }

    /** [text] trimmed and cut to what the API takes, never between the two halves of a character such as an emoji. */
    private fun fitted(text: String): String {
        val cut = text.trim().take(Report.TEXT_MAX)
        return if (cut.isNotEmpty() && cut.last().isHighSurrogate()) cut.dropLast(1) else cut
    }

    override fun save(out: Bundle) {
        out.putString(FROM, from)
        out.putBoolean(SENT, sent)
        out.putBoolean(REPLY, replyOn)
        scrollPosition.save(out)
    }

    override fun createView(context: Context): View {
        val theme = theme()
        val scroll = ActionColumn(context, theme).apply {
            id = SCROLL
            setPicture(ReportWolf.artwork)
        }
        this.scroll = scroll
        scrollPosition.attach(scroll)
        if (sent) showThanks(scroll) else showForm(scroll)
        scrollPosition.restoreAfterRows()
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
        val replyLink = TextLink(context, theme, clock).apply {
            // In line with the fields: its room for a finger stays above and below.
            setPadding(0, paddingTop, paddingRight, paddingBottom)
            setOnClickListener { setReply(!replyOn) }
        }
        this.replyLink = replyLink
        column.addContent(replyLink, Metrics.SPACE_S)
        val emailInput = Input(context, theme).apply {
            id = EMAIL
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            filters = arrayOf(InputFilter.LengthFilter(Report.EMAIL_MAX))
            setHint(R.string.report_email_hint)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) = updateSend()
            })
        }
        this.emailInput = emailInput
        column.addContent(emailInput)
        val emailNote = Label(context, theme, TextStyle.CAPTION, theme.palette.textSecond).apply {
            setText(R.string.report_email_note)
        }
        this.emailNote = emailNote
        column.addContent(emailNote, Metrics.SPACE_S)
        showReply()
        val notKept = Label(context, theme, TextStyle.BODY, theme.palette.attention).apply {
            setText(R.string.report_not_kept)
            visibility = View.GONE
        }
        this.notKept = notKept
        column.addContent(notKept, Metrics.SPACE_M)
        val sendButton = Button(context, theme, clock).apply {
            setText(R.string.report_send)
            setOnClickListener { send(input.text.toString(), emailInput.text.toString().takeIf { replyOn }) }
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
        replyLink = null
        emailInput = null
        emailNote = null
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

    private fun showReply() {
        replyLink?.setText(if (replyOn) R.string.report_reply_off else R.string.report_reply_on)
        val shown = if (replyOn) View.VISIBLE else View.GONE
        emailInput?.visibility = shown
        emailNote?.visibility = shown
    }

    private fun updateSend() {
        val text = input?.text ?: return
        val emailReady = !replyOn || Report.isEmail(emailInput?.text?.toString().orEmpty().trim())
        sendButton?.isEnabled = !keeping && text.isNotBlank() && emailReady
    }

    companion object {
        /** The field's height in lines before the person types, room for a few sentences. */
        private const val INPUT_LINES = 5

        private const val FROM = "from"
        private const val SENT = "sent"
        private const val REPLY = "reply"
        private const val SCROLL = 1
        private const val TEXT = 2
        private const val EMAIL = 3

        /** The screen named in a report when the saved state does not name one. */
        private const val UNKNOWN_SCREEN = "unknown"

        /** The screen the form was opened from, as saved by [save]. */
        fun from(state: Bundle): String = state.getString(FROM) ?: UNKNOWN_SCREEN

        fun sent(state: Bundle): Boolean = state.getBoolean(SENT)

        fun replyOn(state: Bundle): Boolean = state.getBoolean(REPLY)
    }
}
