package com.calmted.biblebyheart.stats

import android.content.Context
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/** The numbers of the stats screens, two to a row, each large over its caption. */
internal object StatTiles {
    /** A number with its [caption], and with [change], how this month moved it, written by [format]. */
    class Tile(val value: String, val caption: Int, val change: Int? = null, val format: (Int) -> String = { "" })

    /** Lays [tiles] into [into] two to a row. */
    fun lay(into: LinearLayout, theme: Theme, tiles: List<Tile>) {
        tiles.chunked(2).forEach { pair ->
            val row = LinearLayout(into.context).apply { orientation = LinearLayout.HORIZONTAL }
            pair.forEach { row.addView(tile(into.context, theme, it), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)) }
            into.addView(row)
        }
    }

    /** Growth in the accent, a fall in the attention red, no change quiet. */
    fun changeColor(theme: Theme, change: Int): Int = when {
        change > 0 -> theme.palette.accent
        change < 0 -> theme.palette.attention
        else -> theme.palette.textSecond
    }

    /**
     * A tile: the value on one line, shrinking to fit the tile's width, with how this month moved
     * it smaller beside it; the caption under it wraps, and the tile grows with it.
     */
    private fun tile(context: Context, theme: Theme, tile: Tile): View {
        val p = theme.palette
        val change = tile.change
        val text = if (change == null) tile.value else "${tile.value} ${tile.format(change)}"
        val value = Label(context, theme, TextStyle.HEADING).apply {
            typeface = theme.typeface(TextStyle.Font.SANS_BOLD)
            gravity = Gravity.CENTER
            maxLines = 1
            setAutoSizeTextTypeUniformWithConfiguration(MIN_VALUE_SIZE, VALUE_SIZE, 1, TypedValue.COMPLEX_UNIT_SP)
            this.text = SpannableString(text).apply {
                if (change != null) {
                    val from = tile.value.length + 1
                    setSpan(RelativeSizeSpan(CHANGE_SHARE), from, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    setSpan(ForegroundColorSpan(changeColor(theme, change)), from, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
        }
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            minimumHeight = theme.dp(TILE)
            setPadding(theme.dp(Metrics.SPACE_XS), theme.dp(Metrics.SPACE_S), theme.dp(Metrics.SPACE_XS), theme.dp(Metrics.SPACE_S))
            addView(value, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, theme.dp(VALUE_HEIGHT)))
            addView(Label(context, theme, TextStyle.CAPTION, p.textSecond).apply {
                setText(tile.caption)
                gravity = Gravity.CENTER
            })
        }
    }

    private const val VALUE_SIZE = 25
    private const val MIN_VALUE_SIZE = 12

    /** The value's line, in dp: room for it at its full size. */
    private const val VALUE_HEIGHT = 36

    /** How large the change beside a value is, as a share of the value. */
    private const val CHANGE_SHARE = 0.52f

    /** A number's tile height at the least, in dp. */
    private const val TILE = 100
}
