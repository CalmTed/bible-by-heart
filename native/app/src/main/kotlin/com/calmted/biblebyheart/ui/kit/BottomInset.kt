package com.calmted.biblebyheart.ui.kit

import android.graphics.Rect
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

    /** The least share of the window a keyboard takes; a smaller loss at the bottom is a system bar. */
    private const val KEYBOARD_SHARE = 0.15f

    /**
     * Calls [apply] with the navigation bar's and the keyboard's room in pixels (0 while it is
     * closed) each time [view] is handed the window's insets, and asks for them again when [view]
     * is attached: the navigator adds a screen after the window handed them out.
     */
    fun follow(view: View, apply: (bar: Int, keyboard: Int) -> Unit) {
        SystemBars.follow(view) { _, bar, keyboard -> apply(bar, keyboard) }
    }

    /**
     * Hides [button] while the keyboard is open: a bottom button that is not for the typing stays
     * under the keyboard, never above it. Read from whether the keyboard shows, not from its room,
     * which some Android versions hand over as a smaller window instead. A view has one such
     * listener: [button] must not follow the insets otherwise.
     */
    fun hideUnderKeyboard(button: View) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            // Before Android 11 the keyboard shrinks the visible part of the window instead.
            val frame = Rect()
            button.viewTreeObserver.addOnGlobalLayoutListener {
                button.getWindowVisibleDisplayFrame(frame)
                val root = button.rootView.height
                val wanted = if (root - frame.bottom > root * KEYBOARD_SHARE) View.INVISIBLE else View.VISIBLE
                if (button.visibility != wanted) button.visibility = wanted
            }
            return
        }
        button.setOnApplyWindowInsetsListener { view, insets ->
            view.visibility = if (insets.isVisible(WindowInsets.Type.ime())) View.INVISIBLE else View.VISIBLE
            insets
        }
    }

    /**
     * Ends [scroll]'s content at both system bars: the scroll's own padding is the navigation bar at
     * the bottom and the status bar at the top ([TopInset]), so nothing scrolls under either.
     */
    fun scrollClear(scroll: View) {
        SystemBars.follow(scroll) { top, bar, _ -> scroll.setPadding(scroll.paddingLeft, top, scroll.paddingRight, bar) }
    }
}
