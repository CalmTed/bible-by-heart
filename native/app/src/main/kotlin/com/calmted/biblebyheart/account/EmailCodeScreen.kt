package com.calmted.biblebyheart.account

import android.content.Context
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.view.View
import android.widget.Toast
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.ui.kit.ActionColumn
import com.calmted.biblebyheart.ui.kit.Button
import com.calmted.biblebyheart.ui.kit.Input
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.kit.TextLink
import com.calmted.biblebyheart.ui.kit.onTextEdited
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * The second sign-in step: the code sent to [email]. The sign-in goes as soon as six digits are
 * typed or pasted, or with Sign in; one that works calls [done]. A wrong or old code says so under
 * the form, never with a count; Send a new code asks for another ([requestCode]).
 */
class EmailCodeScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    private val email: String,
    private val logIn: (email: String, code: String, onResult: (AccountResult<Unit>) -> Unit) -> Unit,
    private val requestCode: (email: String, onResult: (AccountResult<Unit>) -> Unit) -> Unit,
    private val done: () -> Unit,
) : Screen() {
    private var parts: List<View> = emptyList()
    private var code: CheckedField? = null
    private var notice: Label? = null
    private var button: Button? = null
    private var again: TextLink? = null

    /** A sign-in or a new code was asked for and its answer has not come yet. */
    private var waiting = false

    /** The code last sent for a sign-in, so the same code is not sent again on its own. */
    private var tried = ""

    override fun save(out: Bundle) {
        out.putString(EMAIL_KEY, email)
    }

    override fun createView(context: Context): View {
        val theme = theme()
        val column = ActionColumn(context, theme).apply { id = SCROLL }
        column.setBackdrop(AccountBackdrop.of(theme.palette))
        column.addContent(Label(context, theme, TextStyle.TITLE).apply { setText(R.string.sign_in_code_title) })
        column.addContent(
            Label(context, theme, TextStyle.BODY, theme.palette.textSecond).apply {
                text = context.getString(R.string.sign_in_code_intro, email)
            },
            Metrics.SPACE_S,
        )
        // No id: a code restored after a recreate would sign in again by itself.
        val code = CheckedField(theme, Input(context, theme).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            filters = arrayOf(InputFilter.LengthFilter(CODE_TYPED_MAX))
            setHint(R.string.sign_in_code_hint)
            onTextEdited { edited() }
        }, trim = true, breaks = AccountForm::codeBreaks)
        this.code = code
        code.addTo(column, Metrics.SPACE_XL)
        val notice = Label(context, theme, TextStyle.BODY, theme.palette.attention).apply { visibility = View.GONE }
        this.notice = notice
        column.addContent(notice, Metrics.SPACE_M)
        val button = Button(context, theme, clock).apply {
            setText(R.string.sign_in_button)
            setOnClickListener { submit() }
        }
        this.button = button
        column.addAction(button, ActionColumn.FIRST_ACTION_SPACE)
        val again = TextLink(context, theme, clock).apply {
            setText(R.string.sign_in_code_again)
            setOnClickListener { sendAgain() }
        }
        this.again = again
        column.addActionUnderKeyboard(again, Metrics.SPACE_M)
        update()
        parts = column.parts()
        return column
    }

    override fun parts(): List<View> = parts

    /** A whole code signs in by itself, once for each code typed. */
    private fun edited() {
        update()
        val field = code ?: return
        if (field.holds() && AccountForm.code(field.typed()) != tried) submit()
    }

    /** Sign in is possible once a whole code is typed and no answer is waited for. */
    private fun update() {
        code?.refresh()
        button?.isEnabled = !waiting && code?.holds() == true
        again?.isEnabled = !waiting
    }

    private fun submit() {
        val field = code ?: return
        if (waiting || !field.holds()) return
        val digits = AccountForm.code(field.typed())
        tried = digits
        start()
        logIn(email, digits) { outcome ->
            waiting = false
            when (outcome) {
                is AccountResult.Done -> signedIn(notice, done)
                is AccountResult.Refused -> showNotice(AccountForm.codeSignInRefusal(outcome.status).notice)
                is AccountResult.Unavailable -> showNotice(R.string.account_no_answer)
            }
            edited()
        }
    }

    private fun sendAgain() {
        if (waiting) return
        start()
        requestCode(email) { outcome ->
            waiting = false
            when (outcome) {
                is AccountResult.Done -> {
                    tried = ""
                    code?.input?.setText("")
                    notice?.let { Toast.makeText(it.context, R.string.sign_in_code_sent, Toast.LENGTH_SHORT).show() }
                }
                is AccountResult.Refused -> showNotice(AccountForm.codeRequestRefusal(outcome.status).notice)
                is AccountResult.Unavailable -> showNotice(R.string.account_no_answer)
            }
            edited()
        }
    }

    private fun start() {
        waiting = true
        notice?.visibility = View.GONE
        update()
    }

    private fun showNotice(text: Int) {
        notice?.apply {
            setText(text)
            visibility = View.VISIBLE
        }
    }

    companion object {
        private const val SCROLL = 1
        private const val EMAIL_KEY = "email"

        /** Room for a pasted code with spaces or dashes between its digits. */
        private const val CODE_TYPED_MAX = 12

        /** The email a saved code screen was for; null when the state holds none. */
        fun emailOf(state: Bundle): String? = state.getString(EMAIL_KEY)?.takeIf { it.isNotBlank() }
    }
}
