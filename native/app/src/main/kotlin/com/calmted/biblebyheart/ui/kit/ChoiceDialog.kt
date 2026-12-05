package com.calmted.biblebyheart.ui.kit

import android.content.Context
import android.widget.LinearLayout
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * A short list of choices in a [Dialog]: one row per option, the [chosen] one marked. A tap on a
 * row closes the dialog and runs [onChoose] with the row's index.
 */
class ChoiceDialog(
    context: Context,
    theme: Theme,
    clock: FrameClock,
    title: Int,
    options: List<String>,
    chosen: Int,
    private val onChoose: (Int) -> Unit,
) : Dialog(context, theme, clock, title) {
    init {
        options.forEachIndexed { index, option ->
            val row = ListRow(context, theme).apply {
                this.title = option
                isSelected = index == chosen
                if (index == chosen) setTrailing(Label(context, theme, TextStyle.BODY_STRONG, theme.palette.accent).apply { text = CHECK })
                setOnClickListener { choose(index) }
            }
            card.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }
    }

    private fun choose(index: Int) {
        if (isClosing) return
        close()
        onChoose(index)
    }

    private companion object {
        const val CHECK = "✓"
    }
}
