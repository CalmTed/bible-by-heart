package com.calmted.biblebyheart.training

import android.content.Context
import android.text.StaticLayout
import android.text.TextUtils
import android.widget.TextView
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * The sentences around an asked part, quiet, so the part is typed knowing where it stands. At
 * most [LINES] lines show, so the field keeps its room on a small phone: the text [before] the
 * part keeps its last words, the nearest to it, led by "…" where it is cut; the text after keeps
 * its first words and ends in "…".
 */
class SurroundingText(context: Context, theme: Theme, private val full: String, private val before: Boolean) : TextView(context) {
    init {
        theme.style(this, TextStyle.SCRIPTURE_CARD, theme.palette.textSecond)
        maxLines = LINES
        ellipsize = TextUtils.TruncateAt.END
        text = full
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        if (before) {
            val width = MeasureSpec.getSize(widthMeasureSpec) - compoundPaddingLeft - compoundPaddingRight
            if (width > 0) {
                val shown = tail(width)
                if (text.toString() != shown) text = shown
            }
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    /** [full] as it fits in [LINES] lines of [width]: whole, or its last words after "… ". */
    private fun tail(width: Int): String {
        if (lineCount(full, width) <= LINES) return full
        val words = full.split(' ')
        for (from in 1 until words.size) {
            val shown = "$ELLIPSIS " + words.subList(from, words.size).joinToString(" ")
            if (lineCount(shown, width) <= LINES) return shown
        }
        return "$ELLIPSIS " + words.last()
    }

    private fun lineCount(shown: String, width: Int): Int =
        StaticLayout.Builder.obtain(shown, 0, shown.length, paint, width)
            .setLineSpacing(lineSpacingExtra, lineSpacingMultiplier)
            .setIncludePad(includeFontPadding)
            .build()
            .lineCount

    private companion object {
        /** The most lines either side shows. */
        const val LINES = 2

        const val ELLIPSIS = "…"
    }
}
