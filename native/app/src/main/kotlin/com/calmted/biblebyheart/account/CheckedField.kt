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
 * [trim] drops the spaces around the text, for emails and codes.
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
        AccountRule.EMAIL -> R.string.account_rule_email
        AccountRule.CODE -> R.string.account_rule_code
    }
}
