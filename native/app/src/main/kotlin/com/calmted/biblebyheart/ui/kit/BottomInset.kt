package com.calmted.biblebyheart.ui.kit

import android.view.View
import com.calmted.biblebyheart.ui.theme.Metrics

/**
 * The room at the bottom of the window that the system takes: the navigation bar, and the
 * keyboard while it is open. From Android 15 on the window reaches under both, so every screen
 * with content at the bottom ends its last content [GAP] above this room, read here.
 */
object BottomInset {
    /** Between a screen's last content or bottom button and the navigation bar, in dp. */
    const val GAP = Metrics.SPACE_XXL

    /**
     * Calls [apply] with the navigation bar's and the keyboard's room in pixels (0 while it is
     * closed) each time [view] is handed the window's insets, and asks for them again when [view]
     * is attached: the navigator adds a screen after the window handed them out.
     */
    fun follow(view: View, apply: (bar: Int, keyboard: Int) -> Unit) {
        SystemBars.follow(view) { _, bar, keyboard -> apply(bar, keyboard) }
    }

    /**
     * Ends [scroll]'s content at both system bars: the scroll's own padding is the navigation bar at
     * the bottom and the status bar at the top ([TopInset]), so nothing scrolls under either.
     */
    fun scrollClear(scroll: View) {
        SystemBars.follow(scroll) { top, bar, _ -> scroll.setPadding(scroll.paddingLeft, top, scroll.paddingRight, bar) }
    }
}
