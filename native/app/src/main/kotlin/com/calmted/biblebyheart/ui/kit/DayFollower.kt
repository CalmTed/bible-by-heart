package com.calmted.biblebyheart.ui.kit

import android.content.Context
import android.view.View
import java.time.ZoneId

/**
 * Put in a screen that shows today: runs [onNewDay] when the day is another than the one the
 * screen came into sight on. It looks when the app comes back into view, and at midnight while the
 * screen is in sight. It draws nothing and takes no room.
 */
class DayFollower(context: Context, private val onNewDay: () -> Unit) : View(context) {
    private var shown: ShownDay? = null
    private val look = Runnable(::follow)

    init {
        visibility = GONE
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE) follow() else removeCallbacks(look)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        removeCallbacks(look)
    }

    /** Tells a day other than the one shown, and looks again when this one ends. */
    private fun follow() {
        val now = System.currentTimeMillis()
        val today = ShownDay.at(now, ZoneId.systemDefault())
        val before = shown
        shown = today
        removeCallbacks(look)
        postDelayed(look, today.endsIn(now))
        if (before != null && before != today) onNewDay()
    }
}
