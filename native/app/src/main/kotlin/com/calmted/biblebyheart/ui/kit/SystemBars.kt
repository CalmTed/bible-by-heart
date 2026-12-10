package com.calmted.biblebyheart.ui.kit

import android.os.Build
import android.view.View
import android.view.WindowInsets

/**
 * The room the system takes at the window's edges: the status bar at the top, the navigation
 * bar and the open keyboard at the bottom. From Android 15 on the window reaches under them, so
 * a screen reads them here: [TopInset] for the top, [BottomInset] for the bottom.
 */
object SystemBars {
    /**
     * Calls [apply] with the status bar's, the navigation bar's and the keyboard's room in pixels
     * (0 while it is closed) each time [view] is handed the window's insets, and asks for them
     * again when [view] is attached: the navigator adds a screen after the window handed them out.
     * A view has one such listener: a later call replaces an earlier one.
     */
    fun follow(view: View, apply: (top: Int, bar: Int, keyboard: Int) -> Unit) {
        view.setOnApplyWindowInsetsListener { _, insets ->
            // Before Android 11 the window stops at the system bars: nothing is under them.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                apply(
                    insets.getInsets(WindowInsets.Type.statusBars()).top,
                    insets.getInsets(WindowInsets.Type.navigationBars()).bottom,
                    insets.getInsets(WindowInsets.Type.ime()).bottom,
                )
            } else {
                apply(0, 0, 0)
            }
            insets
        }
        view.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) = view.requestApplyInsets()
            override fun onViewDetachedFromWindow(view: View) {}
        })
    }
}
