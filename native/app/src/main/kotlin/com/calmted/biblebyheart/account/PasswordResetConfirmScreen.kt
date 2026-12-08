package com.calmted.biblebyheart.account

import android.content.Context
import android.text.InputType
import android.view.View
import com.calmted.biblebyheart.R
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
 * The second step of a password reset: the code from the email (the code itself or the whole
 * link, see [AccountForm.resetCode]), a new password typed twice, and Change password. The
 * password is held to the same rules as a new account. A changed password says so and [signIn]
 * goes to the sign-in form. A code that is wrong or has run out says so, with what to do.
 */
class PasswordResetConfirmScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    private val confirmReset: (code: String, password: String, onResult: (AccountResult<Unit>) -> Unit) -> Unit,
    private val signIn: () -> Unit,
    private val prefilled: String = "",
) : Screen() {
    private var parts: List<View> = emptyList()
    private var column: ActionColumn? = null
    private var code: Input? = null
    private var password: Input? = null
    private var passwordAgain: Input? = null
    private var mismatch: Label? = null
    private var notice: Label? = null
    private var button: Button? = null

    /** Change password was pressed and its answer has not come yet. */
    private var waiting = false

    override fun createView(context: Context): View {
        val theme = theme()
        val column = ActionColumn(context, theme).apply {
            id = SCROLL
            hidePicture()
        }
        this.column = column
        column.addContent(Label(context, theme, TextStyle.TITLE).apply { setText(R.string.reset_confirm_title) })
        column.addContent(
            Label(context, theme, TextStyle.BODY, theme.palette.textSecond).apply { setText(R.string.reset_confirm_intro) },
            Metrics.SPACE_S,
        )
        val code = Input(context, theme).apply {
            id = CODE
            inputType = InputType.TYPE_CLASS_TEXT
            setHint(R.string.reset_code_hint)
            onTextEdited { updateChange() }
        }
        this.code = code
        code.setText(prefilled)
        column.addContent(code, Metrics.SPACE_XL)
        val password = Input(context, theme).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            // The platform sets a monospace face for passwords; the app keeps its one sans.
            theme.style(this, TextStyle.BODY)
            setHint(R.string.register_password_hint)
            onTextEdited { updateChange() }
        }
        this.password = password
        column.addContent(password, Metrics.SPACE_M)
        val passwordAgain = Input(context, theme).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            theme.style(this, TextStyle.BODY)
            setHint(R.string.register_password_again_hint)
            onTextEdited { updateChange() }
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
        val button = Button(context, theme, clock).apply {
            setText(R.string.reset_code_button)
            setOnClickListener { submit() }
        }
        this.button = button
        column.addAction(button, ActionColumn.FIRST_ACTION_SPACE)
        updateChange()
        parts = column.parts()
        return column
    }

    override fun parts(): List<View> = parts

    /** Change password is possible once a code and a password the rules accept are typed twice, and no answer is waited for. */
    private fun updateChange() {
        val secret = typedPassword()
        mismatch?.visibility = if (typedPasswordAgain().isNotEmpty() && secret != typedPasswordAgain()) View.VISIBLE else View.GONE
        val ready = AccountForm.resetCode(typedCode()).isNotEmpty() &&
            AccountForm.isNewPassword(secret) &&
            secret == typedPasswordAgain()
        button?.isEnabled = !waiting && ready
    }

    private fun submit() {
        val reset = AccountForm.resetCode(typedCode())
        val secret = typedPassword()
        if (waiting || reset.isEmpty() || !AccountForm.isNewPassword(secret) || secret != typedPasswordAgain()) return
        waiting = true
        notice?.visibility = View.GONE
        updateChange()
        confirmReset(reset, secret) { outcome ->
            waiting = false
            when (outcome) {
                is AccountResult.Done -> column?.let(::showChanged)
                is AccountResult.Refused ->
                    showNotice(if (outcome.status in CODE_REFUSED) R.string.reset_code_wrong else R.string.account_check_input)
                is AccountResult.Unavailable -> showNotice(R.string.account_no_answer)
            }
            updateChange()
        }
    }

    /** The password is changed: a line saying so, and the way to sign in. The form is gone. */
    private fun showChanged(column: ActionColumn) {
        val context = column.context
        val theme = theme()
        code = null
        password = null
        passwordAgain = null
        mismatch = null
        notice = null
        button = null
        column.clear()
        column.addContent(Label(context, theme, TextStyle.TITLE).apply { setText(R.string.reset_done_title) })
        column.addContent(
            Label(context, theme, TextStyle.BODY, theme.palette.textSecond).apply { setText(R.string.reset_done) },
            Metrics.SPACE_S,
        )
        column.addAction(
            Button(context, theme, clock).apply {
                setText(R.string.reset_to_sign_in)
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

    private fun typedCode(): String = code?.text?.toString().orEmpty()

    private fun typedPassword(): String = password?.text?.toString().orEmpty()

    private fun typedPasswordAgain(): String = passwordAgain?.text?.toString().orEmpty()

    private companion object {
        const val SCROLL = 1
        const val CODE = 2

        /** The statuses the API answers an unknown, wrong or expired code with. */
        val CODE_REFUSED = setOf(400, 401)
    }
}
