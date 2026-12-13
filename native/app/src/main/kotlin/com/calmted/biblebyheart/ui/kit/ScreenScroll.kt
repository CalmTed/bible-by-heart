package com.calmted.biblebyheart.ui.kit

import android.content.Context
import android.graphics.Canvas
import android.widget.ScrollView

/**
 * A screen's scroll that reaches under the system bars: its padding is not clipped, so the content
 * shows through the navigation bar's room at the bottom, but at the top it goes out of sight at the
 * top padding, the status bar's lower edge ([BottomInset.scrollClear] sets both paddings).
 */
open class ScreenScroll(context: Context) : ScrollView(context) {
    init {
        clipToPadding = false
    }

    override fun dispatchDraw(canvas: Canvas) {
        val saved = canvas.save()
        canvas.clipRect(0, scrollY + paddingTop, width, scrollY + height)
        super.dispatchDraw(canvas)
        canvas.restoreToCount(saved)
    }
}
