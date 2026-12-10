package com.calmted.biblebyheart.ui.kit

import android.view.View
import com.calmted.biblebyheart.ui.theme.Metrics

/**
 * The top of every screen: its first content starts [GAP] below the status bar, and content
 * that scrolls goes out of sight at the status bar's lower edge, never under it.
 */
object TopInset {
    /** Between the status bar and a screen's first content, in dp. */
    const val GAP = Metrics.SPACE_XXL

    /** Calls [apply] with the status bar's room in pixels each time [view] is handed the window's insets. */
    fun follow(view: View, apply: (top: Int) -> Unit) {
        SystemBars.follow(view) { top, _, _ -> apply(top) }
    }

    /**
     * Ends [scroll]'s content at the status bar: the scroll's own top padding is the bar, and its
     * content starts [GAP] below it. Its bottom is left as it is, for a screen with a footer below it.
     */
    fun scrollClear(scroll: View) {
        follow(scroll) { top -> scroll.setPadding(scroll.paddingLeft, top, scroll.paddingRight, scroll.paddingBottom) }
    }
}
