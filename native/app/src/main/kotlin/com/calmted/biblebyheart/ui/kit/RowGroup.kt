package com.calmted.biblebyheart.ui.kit

import android.content.Context
import android.view.View
import android.widget.LinearLayout
import com.calmted.biblebyheart.ui.art.Artwork
import com.calmted.biblebyheart.ui.art.ArtworkView
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/** Rows grouped under an overline heading in one card, each row with a line icon at its start. */
object RowGroup {
    /** The side of a row's icon, in dp. */
    const val ICON = 24

    /** Adds [heading] and a card of [rows] to [column], a hairline between the rows; returns the card. */
    fun addTo(column: LinearLayout, theme: Theme, heading: CharSequence, rows: List<View>): LinearLayout {
        val context = column.context
        val card = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        asCard(card, theme)
        rows.forEachIndexed { i, row ->
            if (i > 0) card.addView(hairline(context, theme))
            card.addView(row)
        }
        addTo(column, theme, heading, card)
        return card
    }

    /** Adds [heading] and the [card] of its rows to [column]. */
    fun addTo(column: LinearLayout, theme: Theme, heading: CharSequence, card: View) {
        column.addView(heading(column.context, theme, heading), spaced(theme, Metrics.SPACE_XXL))
        column.addView(card, spaced(theme, Metrics.SPACE_S))
    }

    /** Gives [view], which holds a group's rows, the look of their card. */
    fun asCard(view: View, theme: Theme) {
        view.background = theme.rounded(theme.palette.surface, Metrics.CORNER)
        view.clipToOutline = true
    }

    /** The line between two rows of a card, in the background color, starting under the rows' titles. */
    fun hairline(context: Context, theme: Theme): View = View(context).apply {
        setBackgroundColor(theme.palette.background)
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, theme.dp(1)).apply {
            marginStart = theme.dp(Metrics.SCREEN_EDGE + ICON + Metrics.SPACE_L)
        }
    }

    /** A group's heading, in the overline style, set in a little from the card's edge. */
    fun heading(context: Context, theme: Theme, text: CharSequence): Label =
        Label(context, theme, TextStyle.OVERLINE, theme.palette.textSecond).apply {
            this.text = text
            setPadding(theme.dp(Metrics.SPACE_XS), 0, 0, 0)
        }

    /** A row titled [title] with [icon] at its start. */
    fun row(context: Context, theme: Theme, icon: Artwork, title: CharSequence): ListRow = ListRow(context, theme).apply {
        this.title = title
        addView(ArtworkView(context, icon, theme.dp(ICON)), 0, LinearLayout.LayoutParams(theme.dp(ICON), theme.dp(ICON)).apply {
            marginEnd = theme.dp(Metrics.SPACE_L)
        })
    }

    private fun spaced(theme: Theme, topDp: Int) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
    ).apply { topMargin = theme.dp(topDp) }
}
