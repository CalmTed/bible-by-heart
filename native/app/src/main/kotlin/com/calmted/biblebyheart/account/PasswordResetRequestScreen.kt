package com.calmted.biblebyheart.account

import android.content.Context
import android.text.InputFilter
import android.text.InputType
import android.view.View
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.feedback.Report
import com.calmted.biblebyheart.ui.kit.ActionColumn
import com.calmted.biblebyheart.ui.kit.Button
import com.calmted.biblebyheart.ui.kit.Input
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.kit.onTextEdited
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * The first step of a password reset: the email of the account, and Send the link. The answer
 * reads the same whether or not an account has that address. Once sent, the screen says so and
 * [openConfirm] opens the form for the code. Asking again within the hour is refused, and the
 * screen says to wait.
 */
class PasswordResetRequestScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    private val requestReset: (email: String, onResult: (AccountResult<Unit>) -> Unit) -> Unit,
    private val openConfirm: () -> Unit,
) : Screen() {
    private var parts: List<View> = emptyList()
    private var column: ActionColumn? = null
    private var email: CheckedField? = null
    private var notice: Label? = null
    private var button: Button? = null

    /** Send the link was pressed and its answer has not come yet. */
    private var waiting = false

    override fun createView(context: Context): View {
        val theme = theme()
        val column = ActionColumn(context, theme).apply { id = SCROLL }
        this.column = column
        column.setBackdrop(AccountBackdrop.of(theme.palette))
        column.addContent(Label(context, theme, TextStyle.TITLE).apply { setText(R.string.reset_title) })
        column.addContent(
            Label(context, theme, TextStyle.BODY, theme.palette.textSecond).apply { setText(R.string.reset_intro) },
            Metrics.SPACE_S,
        )
        val email = CheckedField(theme, Input(context, theme).apply {
            id = EMAIL
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            filters = arrayOf(InputFilter.LengthFilter(Report.EMAIL_MAX))
            setHint(R.string.register_email_hint)
            onTextEdited { updateSend() }
        }, trim = true, breaks = AccountForm::emailBreaks)
        this.email = email
        email.addTo(column, Metrics.SPACE_XL)
        val notice = Label(context, theme, TextStyle.BODY, theme.palette.attention).apply { visibility = View.GONE }
        this.notice = notice
        column.addContent(notice, Metrics.SPACE_M)
        val button = Button(context, theme, clock).apply {
            setText(R.string.reset_button)
            setOnClickListener { submit() }
        }
        this.button = button
        column.addAction(button, ActionColumn.FIRST_ACTION_SPACE)
        updateSend()
        parts = column.parts()
        return column
    }

    override fun parts(): List<View> = parts

    /** Send the link is possible once an email the API accepts is typed, and no answer is waited for. */
    private fun updateSend() {
        email?.refresh()
        button?.isEnabled = !waiting && email?.holds() == true
    }

    private fun submit() {
        val mail = email?.takeIf { it.holds() }?.typed()
        if (waiting || mail == null) return
        waiting = true
        notice?.visibility = View.GONE
        updateSend()
        requestReset(mail) { outcome ->
            waiting = false
            when (outcome) {
                is AccountResult.Done -> column?.let(::showSent)
                is AccountResult.Refused ->
                    showNotice(if (outcome.status == TOO_SOON) R.string.reset_wait else R.string.account_check_input)
                is AccountResult.Unavailable -> showNotice(R.string.account_no_answer)
            }
            updateSend()
        }
    }

    /** The link is on its way: a line saying so, and the way to the code form. The email field is gone. */
    private fun showSent(column: ActionColumn) {
        val context = column.context
        val theme = theme()
        email = null
        notice = null
        button = null
        column.clear()
        column.addContent(Label(context, theme, TextStyle.TITLE).apply { setText(R.string.reset_title) })
        column.addContent(
            Label(context, theme, TextStyle.BODY, theme.palette.textSecond).apply { setText(R.string.reset_sent) },
            Metrics.SPACE_S,
        )
        column.addAction(
            Button(context, theme, clock).apply {
                setText(R.string.reset_next)
                setOnClickListener { openConfirm() }
            },
            ActionColumn.FIRST_ACTION_SPACE,
        )
        parts = column.parts()
    }

    private fun showNotice(text: Int) {
        notice?.apply {
            setText(text)
            visibility = View.VISIBLE
        }
    }

    private companion object {
        const val SCROLL = 1
        const val EMAIL = 2

        /** The status the API answers a second request within the hour with. */
        const val TOO_SOON = 403
    }
}
