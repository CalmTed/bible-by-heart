package com.calmted.biblebyheart.settings

import android.content.Context
import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.widget.LinearLayout
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.ui.kit.Button
import com.calmted.biblebyheart.ui.kit.Dialog
import com.calmted.biblebyheart.ui.kit.Input
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * The puzzle that turns developer mode on: [number] shown, a numeric field for its answer, and
 * [onAnswer] told once with whether the answer was right. The dialog closes on the answer either way.
 */
class DeveloperPasswordDialog(
    context: Context,
    theme: Theme,
    clock: FrameClock,
    private val number: Int,
    private val onAnswer: (Boolean) -> Unit,
) : Dialog(context, theme, clock, R.string.settings_developer_password_title) {
    private val field = Input(context, theme).apply {
        inputType = InputType.TYPE_CLASS_NUMBER
        hint = context.getString(R.string.settings_developer_password_hint)
        imeOptions = EditorInfo.IME_ACTION_DONE
        setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_DONE) submit()
            action == EditorInfo.IME_ACTION_DONE
        }
    }

    init {
        val edge = theme.dp(Metrics.SCREEN_EDGE)
        fun edged(top: Int) = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { setMargins(edge, top, edge, 0) }
        card.addView(
            Label(context, theme, TextStyle.BODY, theme.palette.textSecond).apply {
                text = context.getString(R.string.settings_developer_number, number)
            },
            edged(0),
        )
        card.addView(field, edged(theme.dp(Metrics.SPACE_M)))
        val check = Button(context, theme, clock, Button.Kind.PRIMARY).apply {
            setText(R.string.settings_developer_check)
            setOnClickListener { submit() }
        }
        card.addView(check, edged(theme.dp(Metrics.SPACE_XL)))
        val cancel = Button(context, theme, clock, Button.Kind.SECONDARY).apply {
            setText(R.string.dialog_cancel)
            setOnClickListener { close() }
        }
        card.addView(cancel, edged(theme.dp(Metrics.SPACE_S)).apply { bottomMargin = theme.dp(Metrics.SPACE_M) })
    }

    private fun submit() {
        if (isClosing) return
        val right = DeveloperPassword.isAnswer(number, field.text.toString())
        close()
        onAnswer(right)
    }
}
