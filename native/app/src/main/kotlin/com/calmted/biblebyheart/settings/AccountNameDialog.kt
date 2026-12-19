package com.calmted.biblebyheart.settings

import android.content.Context
import android.text.InputFilter
import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.widget.LinearLayout
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.account.AccountName
import com.calmted.biblebyheart.ui.kit.Button
import com.calmted.biblebyheart.ui.kit.Dialog
import com.calmted.biblebyheart.ui.kit.Input
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.kit.onTextEdited
import com.calmted.biblebyheart.ui.kit.openKeyboard
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * Asks for the account's name, starting from [current]. Save waits for a name the server takes
 * ([AccountName.clean]), the rule standing under the field; [onName] is then told it once, unless
 * it is the one the account has.
 */
class AccountNameDialog(
    context: Context,
    theme: Theme,
    clock: FrameClock,
    private val current: String,
    private val onName: (String) -> Unit,
) : Dialog(context, theme, clock, R.string.account_name_title) {
    private val field = Input(context, theme).apply {
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PERSON_NAME or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        contentDescription = context.getString(R.string.account_name_title)
        filters = arrayOf(InputFilter.LengthFilter(AccountName.MAX))
        imeOptions = EditorInfo.IME_ACTION_DONE
        setText(current)
        setSelection(text.length)
        setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_DONE) save()
            action == EditorInfo.IME_ACTION_DONE
        }
    }

    init {
        val edge = theme.dp(Metrics.SCREEN_EDGE)
        fun edged(top: Int) = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { setMargins(edge, top, edge, 0) }
        card.addView(field, edged(0))
        card.addView(
            Label(context, theme, TextStyle.CAPTION, theme.palette.textSecond).apply {
                text = context.getString(R.string.account_name_rule, AccountName.MIN, AccountName.MAX)
            },
            edged(theme.dp(Metrics.SPACE_S)),
        )
        val save = Button(context, theme, clock, Button.Kind.PRIMARY).apply {
            setText(R.string.passage_editor_save)
            setOnClickListener { save() }
        }
        val check = { save.isEnabled = AccountName.clean(field.text.toString()) != null }
        check()
        field.onTextEdited(check)
        card.addView(save, edged(theme.dp(Metrics.SPACE_XL)))
        val cancel = Button(context, theme, clock, Button.Kind.SECONDARY).apply {
            setText(R.string.dialog_cancel)
            setOnClickListener { close() }
        }
        card.addView(cancel, edged(theme.dp(Metrics.SPACE_S)).apply { bottomMargin = theme.dp(Metrics.SPACE_M) })
        field.openKeyboard()
    }

    private fun save() {
        if (isClosing) return
        val name = AccountName.clean(field.text.toString()) ?: return
        close()
        if (name != current) onName(name)
    }
}
