package com.calmted.biblebyheart.ui.nav

import android.content.Context
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout

/**
 * The one root view of the app: it holds the view of the [Navigator]'s top screen. The screens
 * below stay out of the view tree, so they cost no layout, drawing or accessibility work, while
 * their views are kept by their [Screen]s.
 */
class NavigatorView(context: Context) : FrameLayout(context) {

    fun show(screen: Screen) {
        val view = screen.view(context)
        if (childCount == 1 && getChildAt(0) === view) return
        // A keyboard opened for a field on the leaving screen would cover the next one.
        if (findFocus()?.onCheckIsTextEditor() == true) {
            context.getSystemService(InputMethodManager::class.java)
                ?.hideSoftInputFromWindow(windowToken, 0)
        }
        removeAllViews()
        addView(view, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }
}
