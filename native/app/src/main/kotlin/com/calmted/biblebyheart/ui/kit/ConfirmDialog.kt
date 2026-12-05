package com.calmted.biblebyheart.ui.kit

import android.content.Context
import android.widget.LinearLayout
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * A question in a [Dialog] before something that cannot be undone: [text] under the title, then
 * a [confirm] button of [kind] above a button that only closes the dialog. The confirm button
 * closes it and runs [onConfirm].
 */
class ConfirmDialog(
    context: Context,
    theme: Theme,
    clock: FrameClock,
    title: Int,
    text: Int,
    confirm: Int,
    kind: Button.Kind,
    private val onConfirm: () -> Unit,
) : Dialog(context, theme, clock, title) {
    init {
        val edge = theme.dp(Metrics.SCREEN_EDGE)
        fun edged(top: Int) = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { setMargins(edge, top, edge, 0) }
        card.addView(Label(context, theme, TextStyle.BODY, theme.palette.textSecond).apply { setText(text) }, edged(0))
        val yes = Button(context, theme, clock, kind).apply {
            setText(confirm)
            setOnClickListener { confirm() }
        }
        card.addView(yes, edged(theme.dp(Metrics.SPACE_XL)))
        val no = Button(context, theme, clock, Button.Kind.SECONDARY).apply {
            setText(R.string.dialog_cancel)
            setOnClickListener { close() }
        }
        card.addView(no, edged(theme.dp(Metrics.SPACE_S)).apply { bottomMargin = theme.dp(Metrics.SPACE_M) })
    }

    private fun confirm() {
        if (isClosing) return
        close()
        onConfirm()
    }
}
