package com.calmted.biblebyheart.ui.kit

import android.content.Context
import android.view.Gravity
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme
import kotlin.math.abs

/**
 * The names of [pages] side by side in a pill, a gradient plate under the current one. The plate
 * follows [Pages.position], so it slides with the finger during a swipe; a tap on a name moves the
 * pages there.
 */
class PageSwitch(
    context: Context,
    private val theme: Theme,
    names: List<CharSequence>,
    private val pages: Pages,
) : FrameLayout(context) {
    private val plate = View(context).apply { background = theme.gradient(Metrics.CORNER_PILL) }

    private val labels: List<Label> = names.mapIndexed { i, name ->
        Label(context, theme, TextStyle.BODY_STRONG, theme.palette.textSecond).apply {
            text = name
            gravity = Gravity.CENTER
            isClickable = true
            isFocusable = true
            setOnClickListener { pages.go(i) }
            accessibilityDelegate = object : AccessibilityDelegate() {
                override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
                    super.onInitializeAccessibilityNodeInfo(host, info)
                    info.className = android.widget.RadioButton::class.java.name
                    info.isCheckable = true
                    info.isChecked = pages.current == i
                }
            }
        }
    }

    init {
        background = theme.rounded(theme.palette.surface, Metrics.CORNER_PILL)
        val height = theme.dp(HEIGHT)
        addView(plate, LayoutParams(0, height))
        val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        labels.forEach { row.addView(it, LinearLayout.LayoutParams(0, height, 1f)) }
        addView(row, LayoutParams(LayoutParams.MATCH_PARENT, height))
    }

    /** Puts the plate at [position], in pages, and lights the names it lies under. */
    fun follow(position: Float) {
        if (labels.isEmpty()) return
        plate.translationX = position * width / labels.size
        val p = theme.palette
        labels.forEachIndexed { i, label ->
            val near = (1f - abs(position - i)).coerceIn(0f, 1f)
            label.setTextColor(blend(p.textSecond, p.text, near))
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (labels.isEmpty()) return
        val plateParams = plate.layoutParams
        plateParams.width = w / labels.size
        // A size change arrives during layout: the plate's new width is laid out on the next pass.
        post {
            plate.layoutParams = plateParams
            follow(pages.position)
        }
    }

    private fun blend(from: Int, to: Int, t: Float): Int {
        fun channel(shift: Int): Int {
            val a = (from shr shift) and 0xFF
            val b = (to shr shift) and 0xFF
            return (a + (b - a) * t).toInt() and 0xFF
        }
        return (channel(24) shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
    }

    private companion object {
        const val HEIGHT = 44
    }
}
