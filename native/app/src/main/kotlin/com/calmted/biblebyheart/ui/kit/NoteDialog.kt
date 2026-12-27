package com.calmted.biblebyheart.ui.kit

import android.content.Context
import android.widget.LinearLayout
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/** An explanation in a [Dialog]: [text] under the title, scrolling when it is long, then a button that closes it. */
class NoteDialog(
    context: Context,
    theme: Theme,
    clock: FrameClock,
    title: Int,
    text: Int,
) : Dialog(context, theme, clock, title) {
    init {
        val edge = theme.dp(Metrics.SCREEN_EDGE)
        fun edged(top: Int) = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { setMargins(edge, top, edge, 0) }
        val scroll = CappedScrollView(context).apply {
            addView(Label(context, theme, TextStyle.BODY, theme.palette.textSecond).apply { setText(text) })
        }
        card.addView(scroll, edged(0))
        val close = Button(context, theme, clock, Button.Kind.SECONDARY).apply {
            setText(R.string.dialog_close)
            setOnClickListener { close() }
        }
        card.addView(close, edged(theme.dp(Metrics.SPACE_XL)).apply { bottomMargin = theme.dp(Metrics.SPACE_M) })
    }
}
