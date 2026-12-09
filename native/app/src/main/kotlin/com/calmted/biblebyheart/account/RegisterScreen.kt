package com.calmted.biblebyheart.account

import android.content.Context
import android.text.InputFilter
import android.text.InputType
import android.view.View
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
 * The password rules are written out under the fields. A made account says so, and its Sign in
 * button calls [signIn]; an account the API does not make says what to check, never whether the
 * email or user name is already taken.
 */
class RegisterScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    private val createAccount: (userName: String, email: String, password: String, onResult: (AccountResult<Unit>) -> Unit) -> Unit,
    private val signIn: () -> Unit,
) : Screen() {
    private var parts: List<View> = emptyList()
    private var column: ActionColumn? = null
    private var userName: Input? = null
    private var email: Input? = null
    private var password: Input? = null
    private var passwordAgain: Input? = null
    private var mismatch: Label? = null
    private var notice: Label? = null
    private var button: Button? = null
    private var agreement: AgreeRow? = null

    /** Create account was pressed and its answer has not come yet. */
    private var waiting = false

    override fun createView(context: Context): View {
        val theme = theme()
        val column = ActionColumn(context, theme).apply {
            id = SCROLL
            hidePicture()
        }
        this.column = column
        column.setBackdrop(AccountBackdrop.of(theme.palette))
        column.centerContent()
        column.addContent(Label(context, theme, TextStyle.TITLE).apply { setText(R.string.register_title) })
        val userName = Input(context, theme, leadingIcon = FieldIcons.person(theme.palette.textSecond)).apply {
            id = USER_NAME
            inputType = InputType.TYPE_CLASS_TEXT
            // The autofill hints say which field takes which value, so a saved email never lands in the user name.
            setAutofillHints(View.AUTOFILL_HINT_USERNAME)
            setHint(R.string.register_user_name_hint)
            onTextEdited { updateCreate() }
        }
        this.userName = userName
        column.addContent(userName, Metrics.SPACE_XL)
        val email = Input(context, theme, leadingIcon = FieldIcons.envelope(theme.palette.textSecond)).apply {
            id = EMAIL
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            filters = arrayOf(InputFilter.LengthFilter(Report.EMAIL_MAX))
            setAutofillHints(View.AUTOFILL_HINT_EMAIL_ADDRESS)
            setHint(R.string.register_email_hint)
            onTextEdited { updateCreate() }
        }
        this.email = email
        column.addContent(email, Metrics.SPACE_M)
        val password = Input(context, theme, leadingIcon = FieldIcons.lock(theme.palette.textSecond)).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            // The platform sets a monospace face for passwords; the app keeps its one sans.
            theme.style(this, TextStyle.BODY)
            setAutofillHints(View.AUTOFILL_HINT_PASSWORD)
            setHint(R.string.register_password_hint)
            onTextEdited { updateCreate() }
        }
        this.password = password
        column.addContent(password, Metrics.SPACE_M)
        val passwordAgain = Input(context, theme, leadingIcon = FieldIcons.lock(theme.palette.textSecond)).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            theme.style(this, TextStyle.BODY)
            setAutofillHints(View.AUTOFILL_HINT_PASSWORD)
            setHint(R.string.register_password_again_hint)
            onTextEdited { updateCreate() }
        }
        this.passwordAgain = passwordAgain
        column.addContent(passwordAgain, Metrics.SPACE_M)
        column.addContent(
            Label(context, theme, TextStyle.CAPTION, theme.palette.textSecond).apply { setText(R.string.register_rules) },
            Metrics.SPACE_S,
        )
        val mismatch = Label(context, theme, TextStyle.BODY, theme.palette.attention).apply {
            setText(R.string.register_mismatch)
            visibility = View.GONE
        }
        this.mismatch = mismatch
        column.addContent(mismatch, Metrics.SPACE_M)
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

    /** Create account is possible once every field holds what the rules ask, and no answer is waited for. */
    private fun updateCreate() {
        val secret = typedPassword()
        mismatch?.visibility = if (typedPasswordAgain().isNotEmpty() && secret != typedPasswordAgain()) View.VISIBLE else View.GONE
        val ready = AccountForm.isUserName(typedUserName()) &&
            Report.isEmail(typedEmail()) &&
            AccountForm.isNewPassword(secret) &&
            secret == typedPasswordAgain() &&
            agreement?.agreed == true
        button?.isEnabled = !waiting && ready
    }

    private fun submit() {
        val name = typedUserName()
        val mail = typedEmail()
        val secret = typedPassword()
        if (waiting || !AccountForm.isUserName(name) || !Report.isEmail(mail) ||
            !AccountForm.isNewPassword(secret) || secret != typedPasswordAgain() || agreement?.agreed != true
        ) {
            return
        }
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

    /** The account is made: a line saying so, and the way to sign in. The form is gone. */
    private fun showThanks(column: ActionColumn) {
        val context = column.context
        val theme = theme()
        userName = null
        email = null
        password = null
        passwordAgain = null
        mismatch = null
        notice = null
        button = null
        agreement = null
        column.clear()
        column.addContent(Label(context, theme, TextStyle.TITLE).apply { setText(R.string.register_done_title) })
        column.addContent(
            Label(context, theme, TextStyle.BODY, theme.palette.textSecond).apply { setText(R.string.register_done) },
            Metrics.SPACE_S,
        )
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

    private fun typedUserName(): String = userName?.text?.toString().orEmpty().trim()

    private fun typedEmail(): String = email?.text?.toString().orEmpty().trim()

    private fun typedPassword(): String = password?.text?.toString().orEmpty()

    private fun typedPasswordAgain(): String = passwordAgain?.text?.toString().orEmpty()

    private companion object {
        const val SCROLL = 1
        const val USER_NAME = 2
        const val EMAIL = 3

        /** The status the API answers a name or email that is already in use with. */
        const val CONFLICT = 409
    }
}
