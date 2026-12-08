package com.calmted.biblebyheart.ui.kit

import android.content.Context
import android.view.View.MeasureSpec
import android.widget.LinearLayout
import android.widget.ScrollView
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * A list of choices in a [Dialog]: one row per option, the [chosen] one marked. A tap on a row
 * closes the dialog and runs [onChoose] with the row's index. A list taller than part of the
 * screen scrolls inside the dialog.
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
        val rows = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        options.forEachIndexed { index, option ->
            val row = ListRow(context, theme).apply {
                this.title = option
                isSelected = index == chosen
                if (index == chosen) setTrailing(Label(context, theme, TextStyle.BODY_STRONG, theme.palette.accent).apply { text = CHECK })
                setOnClickListener { choose(index) }
            }
            rows.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }
        val scroll = CappedScrollView(context)
        scroll.addView(rows)
        card.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
    }

    private fun choose(index: Int) {
        if (isClosing) return
        close()
        onChoose(index)
    }

    /** A scroll view no taller than [CAP] of the screen's height, so a long list scrolls within the dialog. */
    private class CappedScrollView(context: Context) : ScrollView(context) {
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val cap = (resources.displayMetrics.heightPixels * CAP).toInt()
            val height = if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.UNSPECIFIED) cap else minOf(MeasureSpec.getSize(heightMeasureSpec), cap)
            super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(height, MeasureSpec.AT_MOST))
        }
    }

    private companion object {
        const val CHECK = "✓"

        /** The share of the screen's height a list of choices may take. */
        const val CAP = 0.6f
    }
}
