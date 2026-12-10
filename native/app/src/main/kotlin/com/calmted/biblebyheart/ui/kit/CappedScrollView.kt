package com.calmted.biblebyheart.ui.kit

import android.content.Context
import android.view.View.MeasureSpec
import android.widget.ScrollView

/** A scroll view no taller than [cap] of the screen's height, so a long list scrolls within a dialog or a sheet. */
class CappedScrollView(context: Context, private val cap: Float = CAP) : ScrollView(context) {
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val most = (resources.displayMetrics.heightPixels * cap).toInt()
        val height = if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.UNSPECIFIED) most else minOf(MeasureSpec.getSize(heightMeasureSpec), most)
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(height, MeasureSpec.AT_MOST))
    }

    companion object {
        /** The share of the screen's height a list of choices may take. */
        const val CAP = 0.6f
    }
}
