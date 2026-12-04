package com.calmted.biblebyheart.ui.kit

import android.content.Context
import android.widget.TextView
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/** A piece of text set in one of the theme's styles, in the text color unless given. */
class Label(
    context: Context,
    theme: Theme,
    style: TextStyle,
    color: Int = theme.palette.text,
) : TextView(context) {
    init {
        theme.style(this, style, color)
    }
}
