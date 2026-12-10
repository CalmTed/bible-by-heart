package com.calmted.biblebyheart.account

import android.view.View
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.ui.art.CheckIcon
import com.calmted.biblebyheart.ui.art.CloseIcon
import com.calmted.biblebyheart.ui.kit.ActionColumn
import com.calmted.biblebyheart.ui.kit.Input
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * A field of an account form that says, as it is typed, whether its text holds the field's rules:
 * a check or a cross at the field's end and, under it, the first rule [breaks] names. An empty
 * field says nothing, nor does one without [breaks], whose text only the server can judge. The
 * rule line keeps its room while empty, so the fields below never move under the finger.
 * [trim] drops the spaces around the text, for names and emails.
 */
class CheckedField(
    theme: Theme,
    val input: Input,
    private val trim: Boolean = false,
    private val breaks: ((String) -> AccountRule?)?,
) {
    private val valid = CheckIcon.of(theme.palette.accent)
    private val invalid = CloseIcon.of(theme.palette.attention)
    private val rule = Label(input.context, theme, TextStyle.CAPTION, theme.palette.attention).apply {
        visibility = View.INVISIBLE
        accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
    }

    /** The text as the form sends it. */
    fun typed(): String = input.text?.toString().orEmpty().let { if (trim) it.trim() else it }

    /** The text is typed and breaks no rule. */
    fun holds(): Boolean = typed().let { it.isNotEmpty() && breaks?.invoke(it) == null }

    /** Adds the field [topDp] below what is above it, and its rule line under it. */
    fun addTo(column: ActionColumn, topDp: Int) {
        column.addContent(input, topDp)
        column.addContent(rule, Metrics.SPACE_XS)
    }

    /** Shows the check or the cross and the broken rule for the text as it is now. */
    fun refresh() {
        val text = typed()
        if (text.isEmpty() || breaks == null) {
            input.setTrailingIcon(null)
            hideRule()
            return
        }
        val broken = breaks(text)
        input.setTrailingIcon(if (broken == null) valid else invalid)
        if (broken == null) {
            hideRule()
        } else {
            rule.setText(ruleText(broken))
            rule.visibility = View.VISIBLE
        }
    }

    private fun hideRule() {
        rule.text = ""
        rule.visibility = View.INVISIBLE
    }

    private fun ruleText(rule: AccountRule): Int = when (rule) {
        AccountRule.USER_NAME_LETTER_FIRST -> R.string.account_rule_user_name_letter_first
        AccountRule.USER_NAME_LETTERS_DIGITS -> R.string.account_rule_user_name_letters_digits
        AccountRule.USER_NAME_LENGTH -> R.string.account_rule_user_name_length
        AccountRule.EMAIL -> R.string.account_rule_email
        AccountRule.IDENTIFIER -> R.string.account_rule_identifier
        AccountRule.PASSWORD_CHARACTERS -> R.string.account_rule_password_characters
        AccountRule.PASSWORD_LENGTH -> R.string.account_rule_password_length
        AccountRule.PASSWORD_LOWERCASE -> R.string.account_rule_password_lowercase
        AccountRule.PASSWORD_UPPERCASE -> R.string.account_rule_password_uppercase
        AccountRule.PASSWORD_DIGIT -> R.string.account_rule_password_digit
        AccountRule.PASSWORD_SYMBOL -> R.string.account_rule_password_symbol
        AccountRule.PASSWORDS_SAME -> R.string.register_mismatch
    }
}
