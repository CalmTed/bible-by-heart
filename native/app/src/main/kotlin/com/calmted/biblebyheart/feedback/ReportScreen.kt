package com.calmted.biblebyheart.feedback

import android.content.Context
import android.content.res.ColorStateList
import android.os.Bundle
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.CheckBox
import android.widget.FrameLayout
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.account.AccountNews
import com.calmted.biblebyheart.account.AccountSummary
import com.calmted.biblebyheart.ui.kit.ActionColumn
import com.calmted.biblebyheart.ui.kit.Button
import com.calmted.biblebyheart.ui.kit.Input
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.kit.ScrollPosition
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * The report form the bug opens: a line on what goes with a report, a field for what went wrong
 * or what the person wishes for, and Send. Below it is an optional email for a reply: a field to
 * type one, or, when the person is signed in, a checkbox that sends the account's email instead.
 * The email goes only when it is given. Send hands the text, the email and the screen the form
 * was opened [from] to [keep], which keeps it on the phone and sends it when it can; once it is
 * kept, the form gives way to a thank-you whose button [close]s the screen. A report not kept says
 * so and the text stays, to send again. [sent] builds the screen as the thank-you, as it was left,
 * and [withAccount] with the account checkbox ticked. [loadAccount] hands over the signed-in
 * account, or null when no one is signed in; it may arrive after the form is shown, and is read
 * again each time [accountNews] tells of a change.
 */
class ReportScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    val from: String,
    sent: Boolean,
    withAccount: Boolean,
    private val keep: (text: String, email: String?, from: String, onKept: (Result<Unit>) -> Unit) -> Unit,
    private val accountNews: AccountNews,
    private val loadAccount: (onLoaded: (Result<AccountSummary?>) -> Unit) -> Unit,
    val close: () -> Unit,
    restoredScrollY: Int = 0,
) : Screen() {
    private val scrollPosition = ScrollPosition(restoredScrollY)

    /** The report is kept: the thank-you is shown. */
    var sent: Boolean = sent
        private set

    /** The signed-in account's email, once it is known; null while no one is signed in. */
    private var account: String? = null

    /** The account's email goes with the report: the checkbox is ticked. Off until the person ticks it. */
    var withAccount: Boolean = withAccount
        private set

    /** Send was pressed and the report is being kept, so it is kept once. */
    private var keeping = false

    private var parts: List<View> = emptyList()
    private var scroll: ActionColumn? = null
    private var input: Input? = null
    private var emailSlot: FrameLayout? = null
    private var emailInput: Input? = null
    private var emailNote: Label? = null
    private var accountBox: CheckBox? = null
    private var sendButton: Button? = null
    private var notKept: Label? = null

    /**
     * Sends [text] as the report, with [email] for a reply when the person gave one, unless the
     * text holds nothing, the email is not one the API takes, or a report is already on its way.
     */
    fun send(text: String, email: String? = null) {
        val replyTo = email?.trim()?.takeIf { it.isNotEmpty() }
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

    /** Ticks or unticks the account's email for a reply; it is ignored when no one is signed in. */
    fun setWithAccount(on: Boolean) {
        if (on == withAccount || sent) return
        withAccount = on
        accountBox?.isChecked = on
    }

    /** [text] trimmed and cut to what the API takes, never between the two halves of a character such as an emoji. */
    private fun fitted(text: String): String {
        val cut = text.trim().take(Report.TEXT_MAX)
        return if (cut.isNotEmpty() && cut.last().isHighSurrogate()) cut.dropLast(1) else cut
    }

    override fun save(out: Bundle) {
        out.putString(FROM, from)
        out.putBoolean(SENT, sent)
        out.putBoolean(ACCOUNT, withAccount)
        scrollPosition.save(out)
    }

    override fun createView(context: Context): View {
        val theme = theme()
        val scroll = ActionColumn(context, theme).apply { id = SCROLL }
        this.scroll = scroll
        scrollPosition.attach(scroll)
        if (sent) showThanks(scroll) else showForm(scroll)
        scrollPosition.restoreAfterRows()
        // With the keyboard up, Send is scrolled into sight above it.
        scroll.onBottomChanged = {
            if (input?.hasFocus() == true) scroll.post { scroll.scrollTo(0, scroll.getChildAt(0)?.height ?: 0) }
        }
        accountNews.follow(scroll) {
            loadAccount { loaded -> loaded.onSuccess { showAccount(it?.email.orEmpty()) } }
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
        column.addContent(
            Label(context, theme, TextStyle.CAPTION, theme.palette.textSecond).apply { text = AppVersion.line(context) },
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
        // The slot holds the email field, or the account checkbox once the account is known.
        val emailSlot = FrameLayout(context)
        this.emailSlot = emailSlot
        account = null
        showEmailField(emailSlot)
        column.addContent(emailSlot, Metrics.SPACE_M)
        val emailNote = Label(context, theme, TextStyle.CAPTION, theme.palette.textSecond).apply {
            setText(R.string.report_email_note)
        }
        this.emailNote = emailNote
        column.addContent(emailNote, Metrics.SPACE_S)
        val notKept = Label(context, theme, TextStyle.BODY, theme.palette.attention).apply {
            setText(R.string.report_not_kept)
            visibility = View.GONE
        }
        this.notKept = notKept
        column.addContent(notKept, Metrics.SPACE_M)
        val sendButton = Button(context, theme, clock).apply {
            setText(R.string.report_send)
            setOnClickListener { send(input.text.toString(), emailFor()) }
        }
        this.sendButton = sendButton
        column.addAction(sendButton, ActionColumn.FIRST_ACTION_SPACE)
        updateSend()
        parts = column.parts()
    }

    /** The email the report goes with: the account's when its checkbox is ticked, else what the email field holds. */
    private fun emailFor(): String? =
        if (account != null) account.takeIf { withAccount } else emailInput?.text?.toString()

    private fun showEmailField(slot: FrameLayout) {
        val emailInput = Input(slot.context, theme()).apply {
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
        slot.removeAllViews()
        slot.addView(emailInput)
    }

    /** Shows the account's checkbox in the email field's place when someone is signed in, the field when [email] is empty. */
    private fun showAccount(email: String) {
        val slot = emailSlot ?: return
        // The tick was for the account it was given for, so it goes with that account.
        if (email.isEmpty() || (account != null && email != account)) withAccount = false
        if (email == account.orEmpty()) return
        if (email.isEmpty()) {
            account = null
            accountBox = null
            showEmailField(slot)
            emailNote?.visibility = View.VISIBLE
            updateSend()
            return
        }
        account = email
        val context = slot.context
        val theme = theme()
        val box = CheckBox(context).apply {
            id = ACCOUNT_BOX
            theme.style(this, TextStyle.BODY, theme.palette.text)
            buttonTintList = ColorStateList.valueOf(theme.palette.accent)
            text = context.getString(R.string.report_account_email, email)
            isChecked = withAccount
            setOnCheckedChangeListener { _, on -> withAccount = on }
        }
        accountBox = box
        slot.removeAllViews()
        // The typed email is dropped with its field: the account's email is the one that goes.
        emailInput = null
        slot.addView(box)
        emailNote?.visibility = View.GONE
        updateSend()
    }

    private fun showThanks(column: ActionColumn) {
        val context = column.context
        val theme = theme()
        input = null
        emailSlot = null
        emailInput = null
        emailNote = null
        accountBox = null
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

    /** Send waits for a text, and for an email when one is typed that the API does not take. */
    private fun updateSend() {
        val text = input?.text ?: return
        val typed = emailInput?.text?.toString().orEmpty().trim()
        val emailReady = typed.isEmpty() || Report.isEmail(typed)
        sendButton?.isEnabled = !keeping && text.isNotBlank() && emailReady
    }

    companion object {
        /** The field's height in lines before the person types, room for a few sentences. */
        private const val INPUT_LINES = 5

        private const val FROM = "from"
        private const val SENT = "sent"
        private const val ACCOUNT = "account"
        private const val SCROLL = 1
        private const val TEXT = 2
        private const val EMAIL = 3
        private const val ACCOUNT_BOX = 4

        /** The screen named in a report when the saved state does not name one. */
        private const val UNKNOWN_SCREEN = "unknown"

        /** The screen the form was opened from, as saved by [save]. */
        fun from(state: Bundle): String = state.getString(FROM) ?: UNKNOWN_SCREEN

        fun sent(state: Bundle): Boolean = state.getBoolean(SENT)

        fun withAccount(state: Bundle): Boolean = state.getBoolean(ACCOUNT)
    }
}
