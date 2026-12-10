package com.calmted.biblebyheart.ui.kit

import android.os.Build
import android.view.View
import android.view.WindowInsets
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
        view.setOnApplyWindowInsetsListener { _, insets ->
            // Before Android 11 the window stops above the system bars: nothing is under them.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                apply(
                    insets.getInsets(WindowInsets.Type.navigationBars()).bottom,
                    insets.getInsets(WindowInsets.Type.ime()).bottom,
                )
            } else {
                apply(0, 0)
            }
            insets
        }
        view.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) = view.requestApplyInsets()
            override fun onViewDetachedFromWindow(view: View) {}
        })
    }

    /** Ends [scroll]'s content above the navigation bar: the scroll's own bottom padding is the bar. */
    fun scrollClear(scroll: View) {
        follow(scroll) { bar, _ -> scroll.setPadding(scroll.paddingLeft, scroll.paddingTop, scroll.paddingRight, bar) }
    }
}
