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
 * The sign-in form: an email or a user name, a password, and Sign in. A sign-in that works calls
 * [done]. One that does not says what to check in guidance under the form, never with a count;
 * [openRegister] opens the form for a new account and [openReset] the form that sends a reset
 * link. The password is not kept with the screen's state, so it is never written to a saved
 * instance.
 */
class SignInScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    private val logIn: (email: String, password: String, onResult: (AccountResult<Unit>) -> Unit) -> Unit,
    private val openRegister: () -> Unit,
    private val openReset: () -> Unit,
    private val done: () -> Unit,
) : Screen() {
    private var parts: List<View> = emptyList()
    private var column: ActionColumn? = null
    private var identifier: Input? = null
    private var password: Input? = null
    private var notice: Label? = null
    private var button: Button? = null

    /** Sign in was pressed and its answer has not come yet. */
    private var waiting = false

    override fun createView(context: Context): View {
        val theme = theme()
        val column = ActionColumn(context, theme).apply {
            id = SCROLL
            hidePicture()
        }
        this.column = column
        column.addContent(Label(context, theme, TextStyle.TITLE).apply { setText(R.string.sign_in_title) })
        column.addContent(
            Label(context, theme, TextStyle.BODY, theme.palette.textSecond).apply { setText(R.string.sign_in_intro) },
            Metrics.SPACE_S,
        )
        column.setBackdrop(AccountBackdrop.of(theme.palette))
        column.centerContent()
        val identifier = Input(context, theme, leadingIcon = FieldIcons.envelope(theme.palette.textSecond)).apply {
            id = IDENTIFIER
            inputType = InputType.TYPE_CLASS_TEXT
            filters = arrayOf(InputFilter.LengthFilter(Report.EMAIL_MAX))
            setHint(R.string.sign_in_identifier_hint)
            onTextEdited { updateSignIn() }
        }
        this.identifier = identifier
        column.addContent(identifier, Metrics.SPACE_XL)
        val password = Input(context, theme, leadingIcon = FieldIcons.lock(theme.palette.textSecond)).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            // The platform sets a monospace face for passwords; the app keeps its one sans.
            theme.style(this, TextStyle.BODY)
            setHint(R.string.sign_in_password_hint)
            onTextEdited { updateSignIn() }
        }
        this.password = password
        column.addContent(password, Metrics.SPACE_M)
        val notice = Label(context, theme, TextStyle.BODY, theme.palette.attention).apply { visibility = View.GONE }
        this.notice = notice
        column.addContent(notice, Metrics.SPACE_M)
        val button = Button(context, theme, clock).apply {
            setText(R.string.sign_in_button)
            setOnClickListener { submit() }
        }
        this.button = button
        column.addAction(button, ActionColumn.FIRST_ACTION_SPACE)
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
        val ready = AccountForm.isIdentifier(typedIdentifier()) && typedPassword().isNotEmpty()
        button?.isEnabled = !waiting && ready
    }

    private fun submit() {
        val email = typedIdentifier()
        val secret = typedPassword()
        if (waiting || !AccountForm.isIdentifier(email) || secret.isEmpty()) return
        waiting = true
        notice?.visibility = View.GONE
        updateSignIn()
        logIn(email, secret) { outcome ->
            waiting = false
            when (outcome) {
                is AccountResult.Done -> {
                    column?.let { Toast.makeText(it.context, R.string.sign_in_done, Toast.LENGTH_SHORT).show() }
                    done()
                }
                is AccountResult.Refused -> showNotice(refusalText(AccountForm.signInRefusal(outcome.status)))
                is AccountResult.Unavailable -> showNotice(R.string.account_no_answer)
            }
            updateSignIn()
        }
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

    private fun typedIdentifier(): String = identifier?.text?.toString().orEmpty().trim()

    private fun typedPassword(): String = password?.text?.toString().orEmpty()

    private companion object {
        const val SCROLL = 1
        const val IDENTIFIER = 2
    }
}
