package com.calmted.biblebyheart.settings

import android.content.Context
import android.widget.LinearLayout
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.ui.kit.Button
import com.calmted.biblebyheart.ui.kit.Dialog
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * The question before an account is deleted, with two ways to go on: the account only, which
 * keeps the phone's passages, history and settings, or the account and the phone's data too.
 * [onChoose] runs with whether the phone's data goes, after the dialog has closed.
 */
class DeleteAccountDialog(
    context: Context,
    theme: Theme,
    clock: FrameClock,
    private val onChoose: (wipePhone: Boolean) -> Unit,
) : Dialog(context, theme, clock, R.string.delete_account_title) {
    init {
        val edge = theme.dp(Metrics.SCREEN_EDGE)
        fun edged(top: Int) = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { setMargins(edge, top, edge, 0) }
        card.addView(Label(context, theme, TextStyle.BODY, theme.palette.textSecond).apply { setText(R.string.delete_account_text) }, edged(0))
        card.addView(choice(context, theme, clock, R.string.delete_account_only, wipePhone = false), edged(theme.dp(Metrics.SPACE_XL)))
        card.addView(choice(context, theme, clock, R.string.delete_account_and_phone, wipePhone = true), edged(theme.dp(Metrics.SPACE_S)))
        val no = Button(context, theme, clock, Button.Kind.SECONDARY).apply {
            setText(R.string.dialog_cancel)
            setOnClickListener { close() }
        }
        card.addView(no, edged(theme.dp(Metrics.SPACE_S)).apply { bottomMargin = theme.dp(Metrics.SPACE_M) })
    }

    private fun choice(context: Context, theme: Theme, clock: FrameClock, label: Int, wipePhone: Boolean): Button =
        Button(context, theme, clock, Button.Kind.DANGER).apply {
            setText(label)
            setOnClickListener {
                if (isClosing) return@setOnClickListener
                close()
                onChoose(wipePhone)
            }
        }
}
