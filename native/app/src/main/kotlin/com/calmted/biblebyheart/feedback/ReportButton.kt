package com.calmted.biblebyheart.feedback

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.ui.art.BugIcon
import com.calmted.biblebyheart.ui.kit.IconButton
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * The small bug at the top of a screen that opens the report form: quiet, in the second text
 * color. [open] runs on a tap.
 */
class ReportButton(context: Context, theme: Theme, clock: FrameClock, open: () -> Unit) :
    IconButton(context, theme, clock, BugIcon.of(theme.palette.textSecond), R.string.report_open, open) {

    companion object {
        /** The touch target's side, in dp. */
        const val SIZE = IconButton.SIZE

        /**
         * A screen's [title] with the button for [open] at the end of its row, the bug's own edge
         * in line with the content's edge while its touch target reaches past it. [actions], such
         * as an add button or a Save link, sit between the title and the bug; an icon button
         * takes a touch target's square, any other action its own size.
         */
        fun titleRow(
            context: Context,
            theme: Theme,
            clock: FrameClock,
            title: View,
            open: () -> Unit,
            actions: List<View> = emptyList(),
        ): LinearLayout =
            LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                actions.forEach { action ->
                    val wrap = LinearLayout.LayoutParams.WRAP_CONTENT
                    addView(
                        action,
                        if (action is IconButton) LinearLayout.LayoutParams(theme.dp(SIZE), theme.dp(SIZE)) else LinearLayout.LayoutParams(wrap, wrap),
                    )
                }
                addView(
                    ReportButton(context, theme, clock, open),
                    LinearLayout.LayoutParams(theme.dp(SIZE), theme.dp(SIZE)).apply {
                        marginStart = theme.dp(Metrics.SPACE_S)
                        marginEnd = -theme.dp((SIZE - IconButton.ICON) / 2)
                    },
                )
            }
    }
}
