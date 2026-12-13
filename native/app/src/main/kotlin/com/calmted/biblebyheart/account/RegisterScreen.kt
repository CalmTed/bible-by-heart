package com.calmted.biblebyheart.account

import android.content.Context
import android.text.InputFilter
import android.text.InputType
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
 * The form for a new account: a user name, an email, a password typed twice, and Create account.
 * Each field shows as it is typed whether it holds its rules, and the rule it breaks under it. A made account says so, and its Sign in
 * button calls [signIn]. Sign in with Google ([logInWithGoogle]) needs the agreement only; it makes
 * the account and signs in at once, then calls [done]. An account the API does not make says what to check, never whether the
 * email or user name is already taken.
 */
class RegisterScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    private val createAccount: (userName: String, email: String, password: String, onResult: (AccountResult<Unit>) -> Unit) -> Unit,
    private val logInWithGoogle: (onEnded: (GoogleOutcome) -> Unit) -> Unit,
    private val signIn: () -> Unit,
    private val done: () -> Unit,
) : Screen() {
    private var parts: List<View> = emptyList()
    private var column: ActionColumn? = null
    private var fields: List<CheckedField> = emptyList()
    private var notice: Label? = null
    private var button: Button? = null
    private var google: Button? = null
    private var agreement: AgreeRow? = null

    /** Create account or Sign in with Google was pressed and its answer has not come yet. */
    private var waiting = false

    override fun createView(context: Context): View {
        val theme = theme()
        val column = ActionColumn(context, theme).apply { id = SCROLL }
        this.column = column
        column.setBackdrop(AccountBackdrop.of(theme.palette))
        column.addContent(Label(context, theme, TextStyle.TITLE).apply { setText(R.string.register_title) })
        val userName = CheckedField(theme, Input(context, theme, leadingIcon = FieldIcons.person(theme.palette.textSecond)).apply {
            id = USER_NAME
            inputType = InputType.TYPE_CLASS_TEXT
            // The autofill hints say which field takes which value, so a saved email never lands in the user name.
            setAutofillHints(View.AUTOFILL_HINT_USERNAME)
            setHint(R.string.register_user_name_hint)
            onTextEdited { updateCreate() }
        }, trim = true, breaks = AccountForm::userNameBreaks)
        userName.addTo(column, Metrics.SPACE_XL)
        val email = CheckedField(theme, Input(context, theme, leadingIcon = FieldIcons.envelope(theme.palette.textSecond)).apply {
            id = EMAIL
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            filters = arrayOf(InputFilter.LengthFilter(Report.EMAIL_MAX))
            setAutofillHints(View.AUTOFILL_HINT_EMAIL_ADDRESS)
            setHint(R.string.register_email_hint)
            onTextEdited { updateCreate() }
        }, trim = true, breaks = AccountForm::emailBreaks)
        email.addTo(column, Metrics.SPACE_XS)
        val password = CheckedField(theme, Input(context, theme, leadingIcon = FieldIcons.lock(theme.palette.textSecond)).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            // The platform sets a monospace face for passwords; the app keeps its one sans.
            theme.style(this, TextStyle.BODY)
            setAutofillHints(View.AUTOFILL_HINT_PASSWORD)
            setHint(R.string.register_password_hint)
            onTextEdited { updateCreate() }
        }, breaks = AccountForm::newPasswordBreaks)
        password.addTo(column, Metrics.SPACE_XS)
        val passwordAgain = CheckedField(theme, Input(context, theme, leadingIcon = FieldIcons.lock(theme.palette.textSecond)).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            theme.style(this, TextStyle.BODY)
            setAutofillHints(View.AUTOFILL_HINT_PASSWORD)
            setHint(R.string.register_password_again_hint)
            onTextEdited { updateCreate() }
        }) { AccountForm.passwordAgainBreaks(password.typed(), it) }
        passwordAgain.addTo(column, Metrics.SPACE_XS)
        fields = listOf(userName, email, password, passwordAgain)
        val notice = Label(context, theme, TextStyle.BODY, theme.palette.attention).apply { visibility = View.GONE }
        this.notice = notice
        column.addContent(notice, Metrics.SPACE_M)
        val agreement = AgreeRow(context, theme, clock) { updateCreate() }
        this.agreement = agreement
        column.addContent(agreement, Metrics.SPACE_L)
        val button = Button(context, theme, clock).apply {
            setText(R.string.register_button)
            setOnClickListener { submit() }
        }
        this.button = button
        column.addAction(button, ActionColumn.FIRST_ACTION_SPACE)
        val google = googleButton(context, theme, clock, ::submitGoogle)
        this.google = google
        column.addActionUnderKeyboard(google, Metrics.SPACE_M)
        column.addAction(
            TextLink(context, theme, clock).apply {
                setText(R.string.register_to_sign_in)
                setOnClickListener { signIn() }
            },
            Metrics.SPACE_M,
        )
        updateCreate()
        parts = column.parts()
        return column
    }

    override fun parts(): List<View> = parts

    /** Create account is possible once every field holds its rules and the agreement is on, and no answer is waited for. */
    private fun updateCreate() {
        fields.forEach(CheckedField::refresh)
        button?.isEnabled = !waiting && ready()
        google?.isEnabled = !waiting && agreement?.agreed == true
    }

    private fun ready(): Boolean = fields.isNotEmpty() && fields.all(CheckedField::holds) && agreement?.agreed == true

    private fun submit() {
        if (waiting || !ready()) return
        val (name, mail, secret) = fields.map(CheckedField::typed)
        waiting = true
        notice?.visibility = View.GONE
        updateCreate()
        createAccount(name, mail, secret) { outcome ->
            waiting = false
            when (outcome) {
                is AccountResult.Done -> column?.let(::showThanks)
                is AccountResult.Refused ->
                    showNotice(if (outcome.status == CONFLICT) R.string.register_refused else R.string.account_check_input)
                is AccountResult.Unavailable -> showNotice(R.string.account_no_answer)
            }
            updateCreate()
        }
    }

    private fun submitGoogle() {
        if (waiting || agreement?.agreed != true) return
        waiting = true
        notice?.visibility = View.GONE
        updateCreate()
        logInWithGoogle { outcome ->
            waiting = false
            if (outcome == GoogleOutcome.SIGNED_IN) {
                column?.let { Toast.makeText(it.context, R.string.sign_in_done, Toast.LENGTH_SHORT).show() }
                done()
            } else {
                outcome.notice?.let(::showNotice)
            }
            updateCreate()
        }
    }

    /** The account is made: its title, and the way to sign in. The form is gone. */
    private fun showThanks(column: ActionColumn) {
        val context = column.context
        val theme = theme()
        fields = emptyList()
        notice = null
        button = null
        google = null
        agreement = null
        column.clear()
        column.addContent(Label(context, theme, TextStyle.TITLE).apply { setText(R.string.register_done_title) })
        column.addAction(
            Button(context, theme, clock).apply {
                setText(R.string.register_to_sign_in)
                setOnClickListener { signIn() }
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
        const val USER_NAME = 2
        const val EMAIL = 3

        /** The status the API answers a name or email that is already in use with. */
        const val CONFLICT = 409
    }
}
