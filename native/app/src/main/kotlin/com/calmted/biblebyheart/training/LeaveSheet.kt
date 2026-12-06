package com.calmted.biblebyheart.training

import android.content.Context
import android.widget.LinearLayout
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.ui.kit.Button
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.kit.Sheet
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * Asks before leaving a session: "Keep training" on top, the likely choice, only closes the
 * sheet; "Leave" under it closes it and runs [onLeave].
 */
class LeaveSheet(context: Context, theme: Theme, clock: FrameClock, private val onLeave: () -> Unit) : Sheet(context, theme, clock) {
    init {
        fun below(gap: Int) = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { topMargin = theme.dp(gap) }
        card.addView(Label(context, theme, TextStyle.HEADING).apply { setText(R.string.training_leave_question) })
        card.addView(Button(context, theme, clock).apply {
            setText(R.string.training_keep)
            setOnClickListener { close() }
        }, below(Metrics.SPACE_XL))
        card.addView(Button(context, theme, clock, Button.Kind.SECONDARY).apply {
            setText(R.string.training_leave)
            setOnClickListener { leave() }
        }, below(Metrics.SPACE_S))
    }

    private fun leave() {
        if (isClosing) return
        close()
        onLeave()
    }
}
