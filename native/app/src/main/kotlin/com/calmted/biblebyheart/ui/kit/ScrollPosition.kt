package com.calmted.biblebyheart.ui.kit

import android.os.Bundle
import android.view.ViewTreeObserver
import android.widget.ScrollView

/**
 * Keeps a screen's scroll position when the screen is built again, such as after a change of
 * theme or language. The rows of a screen often arrive after its view is built, so the position
 * is applied once they are in, not when the view is made.
 *
 * Use: [attach] the page's scroll view when it is built, [save] from the screen's save, and call
 * [restoreAfterRows] each time rows are added; only the first call after a rebuild scrolls.
 */
class ScrollPosition(restoredY: Int = 0) {
    private var scroll: ScrollView? = null

    /** The position still to apply after a rebuild; zero once it is applied. */
    private var pending = restoredY

    fun attach(view: ScrollView) {
        scroll = view
    }

    fun save(out: Bundle) {
        out.putInt(KEY, savedScrollY(pending, scroll?.scrollY ?: 0))
    }

    /** Scrolls to the saved position at the first layout after the rows are added; does nothing once applied. */
    fun restoreAfterRows() {
        val view = scroll ?: return
        if (pending == 0) return
        view.viewTreeObserver.addOnGlobalLayoutListener(object : ViewTreeObserver.OnGlobalLayoutListener {
            override fun onGlobalLayout() {
                view.viewTreeObserver.removeOnGlobalLayoutListener(this)
                if (pending == 0) return
                view.scrollTo(0, pending)
                pending = 0
            }
        })
    }

    companion object {
        private const val KEY = "scroll-y"

        /** The position a saved state holds; zero when it holds none. */
        fun savedY(state: Bundle): Int = state.getInt(KEY)
    }
}

/**
 * The position to save: the one still waiting to be applied, or else where the page is now. A
 * page saved before its rows arrive keeps the position it was rebuilt with.
 */
internal fun savedScrollY(pending: Int, current: Int): Int = if (pending > 0) pending else current
