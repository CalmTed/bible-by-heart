package com.calmted.biblebyheart.account

import android.content.Context
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.view.View
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.feedback.Report
import com.calmted.biblebyheart.ui.art.FieldIcons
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
 * The first sign-in step: an email and Send the code. The field shows as it is typed whether it is
 * an email. A code that went out opens the form for it ([openCode]); a request that did not says
 * why under the form. Sign in with Google signs in through Google's own sheet ([logInWithGoogle])
 * and calls [done]. Either way the first sign-in makes the account, which the line under the
 * buttons says, with the Privacy policy and the Terms of use.
 */
class SignInScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    private val requestCode: (email: String, onResult: (AccountResult<Unit>) -> Unit) -> Unit,
    private val logInWithGoogle: (onEnded: (GoogleOutcome) -> Unit) -> Unit,
    private val openCode: (email: String) -> Unit,
    private val done: () -> Unit,
) : Screen() {
    private var parts: List<View> = emptyList()
    private var email: CheckedField? = null
    private var notice: Label? = null
    private var button: Button? = null
    private var google: Button? = null

    /** A request was sent and its answer has not come yet. */
    private var waiting = false

    override fun createView(context: Context): View {
        val theme = theme()
        val column = ActionColumn(context, theme).apply { id = SCROLL }
        column.addContent(Label(context, theme, TextStyle.TITLE).apply { setText(R.string.sign_in_title) })
        column.addContent(
            Label(context, theme, TextStyle.BODY, theme.palette.textSecond).apply { setText(R.string.sign_in_intro) },
            Metrics.SPACE_S,
        )
        column.setBackdrop(AccountBackdrop.of(theme.palette))
        val email = CheckedField(theme, Input(context, theme, leadingIcon = FieldIcons.envelope(theme.palette.textSecond)).apply {
            id = EMAIL
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            filters = arrayOf(InputFilter.LengthFilter(Report.EMAIL_MAX))
            setHint(R.string.sign_in_email_hint)
            onTextEdited { update() }
        }, trim = true, breaks = AccountForm::emailBreaks)
        this.email = email
        email.addTo(column, Metrics.SPACE_XL)
        val notice = Label(context, theme, TextStyle.BODY, theme.palette.attention).apply { visibility = View.GONE }
        this.notice = notice
        column.addContent(notice, Metrics.SPACE_M)
        val button = Button(context, theme, clock).apply {
            setText(R.string.sign_in_send_code)
            setOnClickListener { submit() }
        }
        this.button = button
        column.addAction(button, ActionColumn.FIRST_ACTION_SPACE)
        val google = googleButton(context, theme, clock, ::submitGoogle)
        this.google = google
        column.addActionUnderKeyboard(google, Metrics.SPACE_M)
        column.addActionUnderKeyboard(
            LegalText.view(context, theme, R.string.sign_in_agree, TextStyle.CAPTION).apply { gravity = Gravity.CENTER },
            Metrics.SPACE_S,
        )
        update()
        parts = column.parts()
        return column
    }

    override fun parts(): List<View> = parts

    /** Send the code is possible once an email is typed and no answer is waited for. */
    private fun update() {
        email?.refresh()
        button?.isEnabled = !waiting && email?.holds() == true
        google?.isEnabled = !waiting
    }

    private fun submit() {
        val field = email ?: return
        if (waiting || !field.holds()) return
        val typed = field.typed()
        start()
        requestCode(typed) { outcome ->
            waiting = false
            when (outcome) {
                is AccountResult.Done -> openCode(typed)
                is AccountResult.Refused -> showNotice(AccountForm.codeRequestRefusal(outcome.status).notice)
                is AccountResult.Unavailable -> showNotice(R.string.account_no_answer)
            }
            update()
        }
    }

    private fun submitGoogle() {
        if (waiting) return
        start()
        logInWithGoogle { outcome ->
            waiting = false
            if (outcome == GoogleOutcome.SIGNED_IN) signedIn(notice, done) else outcome.notice?.let(::showNotice)
            update()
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

    private companion object {
        const val SCROLL = 1
        const val EMAIL = 2
    }
}
