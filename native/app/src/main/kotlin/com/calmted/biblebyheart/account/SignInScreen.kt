package com.calmted.biblebyheart.account

import android.content.Context
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Toast
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.feedback.Report
import com.calmted.biblebyheart.ui.art.FieldIcons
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
 * The sign-in form: an email or a user name, a password, and Sign in. Each field shows as it is
 * typed whether it holds its rules, and the rule it breaks under it. A sign-in that works calls
 * [done]. One that does not says what to check in guidance under the form, never with a count;
 * Sign in with Google signs in through Google's own sheet ([logInWithGoogle]) and ends the same way.
 * [openRegister] opens the form for a new account and [openReset] the form that sends a reset
 * link. The password is not kept with the screen's state, so it is never written to a saved
 * instance.
 */
class SignInScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    private val logIn: (email: String, password: String, onResult: (AccountResult<Unit>) -> Unit) -> Unit,
    private val logInWithGoogle: (onEnded: (GoogleOutcome) -> Unit) -> Unit,
    private val openRegister: () -> Unit,
    private val openReset: () -> Unit,
    private val done: () -> Unit,
) : Screen() {
    private var parts: List<View> = emptyList()
    private var column: ActionColumn? = null
    private var fields: List<CheckedField> = emptyList()
    private var notice: Label? = null
    private var button: Button? = null
    private var google: Button? = null

    /** A sign-in was pressed and its answer has not come yet. */
    private var waiting = false

    override fun createView(context: Context): View {
        val theme = theme()
        val column = ActionColumn(context, theme).apply { id = SCROLL }
        this.column = column
        column.addContent(Label(context, theme, TextStyle.TITLE).apply { setText(R.string.sign_in_title) })
        column.addContent(
            Label(context, theme, TextStyle.BODY, theme.palette.textSecond).apply { setText(R.string.sign_in_intro) },
            Metrics.SPACE_S,
        )
        column.setBackdrop(AccountBackdrop.of(theme.palette))
        val identifier = CheckedField(theme, Input(context, theme, leadingIcon = FieldIcons.envelope(theme.palette.textSecond)).apply {
            id = IDENTIFIER
            inputType = InputType.TYPE_CLASS_TEXT
            filters = arrayOf(InputFilter.LengthFilter(Report.EMAIL_MAX))
            setHint(R.string.sign_in_identifier_hint)
            onTextEdited { updateSignIn() }
        }, trim = true, breaks = AccountForm::identifierBreaks)
        identifier.addTo(column, Metrics.SPACE_XL)
        // A password is only checked by the server here, so one of any shape can sign in.
        val password = CheckedField(theme, Input(context, theme, leadingIcon = FieldIcons.lock(theme.palette.textSecond)).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            // The platform sets a monospace face for passwords; the app keeps its one sans.
            theme.style(this, TextStyle.BODY)
            setHint(R.string.sign_in_password_hint)
            onTextEdited { updateSignIn() }
        }) { null }
        password.addTo(column, Metrics.SPACE_XS)
        fields = listOf(identifier, password)
        val notice = Label(context, theme, TextStyle.BODY, theme.palette.attention).apply { visibility = View.GONE }
        this.notice = notice
        column.addContent(notice, Metrics.SPACE_M)
        val button = Button(context, theme, clock).apply {
            setText(R.string.sign_in_button)
            setOnClickListener { submit() }
        }
        this.button = button
        column.addAction(button, ActionColumn.FIRST_ACTION_SPACE)
        val google = googleButton(context, theme, clock, ::submitGoogle)
        this.google = google
        column.addActionUnderKeyboard(google, Metrics.SPACE_M)
        column.addActionUnderKeyboard(
            LegalText.view(context, theme, R.string.google_agree, TextStyle.CAPTION).apply { gravity = Gravity.CENTER },
            Metrics.SPACE_S,
        )
        column.addContent(
            TextLink(context, theme, clock).apply {
                setText(R.string.sign_in_forgot)
                setOnClickListener { openReset() }
            },
            Metrics.SPACE_M,
        )
        column.addContent(
            TextLink(context, theme, clock).apply {
                setText(R.string.sign_in_create)
                setOnClickListener { openRegister() }
            },
            Metrics.SPACE_M,
        )
        updateSignIn()
        parts = column.parts()
        return column
    }

    override fun parts(): List<View> = parts

    /** Sign in is possible once an email or a user name and a password are typed, and no answer is waited for. */
    private fun updateSignIn() {
        fields.forEach(CheckedField::refresh)
        button?.isEnabled = !waiting && ready()
        google?.isEnabled = !waiting
    }

    private fun ready(): Boolean = fields.isNotEmpty() && fields.all(CheckedField::holds)

    private fun submit() {
        if (waiting || !ready()) return
        val (email, secret) = fields.map(CheckedField::typed)
        waiting = true
        notice?.visibility = View.GONE
        updateSignIn()
        logIn(email, secret) { outcome ->
            waiting = false
            when (outcome) {
                is AccountResult.Done -> finish()
                is AccountResult.Refused -> showNotice(refusalText(AccountForm.signInRefusal(outcome.status)))
                is AccountResult.Unavailable -> showNotice(R.string.account_no_answer)
            }
            updateSignIn()
        }
    }

    private fun submitGoogle() {
        if (waiting) return
        waiting = true
        notice?.visibility = View.GONE
        updateSignIn()
        logInWithGoogle { outcome ->
            waiting = false
            if (outcome == GoogleOutcome.SIGNED_IN) finish() else outcome.notice?.let(::showNotice)
            updateSignIn()
        }
    }

    private fun finish() {
        column?.let { Toast.makeText(it.context, R.string.sign_in_done, Toast.LENGTH_SHORT).show() }
        done()
    }

    private fun refusalText(refusal: SignInRefusal): Int = when (refusal) {
        SignInRefusal.WRONG -> R.string.sign_in_wrong
        SignInRefusal.LIMITED -> R.string.sign_in_limited
        SignInRefusal.CHECK_INPUT -> R.string.account_check_input
    }

    private fun showNotice(text: Int) {
        notice?.apply {
            setText(text)
            visibility = View.VISIBLE
        }
    }

    private companion object {
        const val SCROLL = 1
        const val IDENTIFIER = 2
    }
}
