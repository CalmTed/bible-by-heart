package com.calmted.biblebyheart.ui.kit

import android.content.Context
import android.widget.LinearLayout
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Theme

/** A raised surface with rounded corners that stacks its children from top to bottom. */
class Card(context: Context, theme: Theme) : LinearLayout(context) {
    init {
        orientation = VERTICAL
        val edge = theme.dp(Metrics.SCREEN_EDGE)
        setPadding(edge, edge, edge, edge)
        background = theme.rounded(theme.palette.surface, Metrics.CORNER)
    }
}
