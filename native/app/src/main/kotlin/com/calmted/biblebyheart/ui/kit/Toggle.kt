package com.calmted.biblebyheart.ui.kit

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import com.calmted.biblebyheart.ui.motion.AnimatedValue
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.blend
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Motion
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * An on/off switch drawn at the end of a row: the accent gradient track with the knob at the end
 * when on, the empty-mark track with the knob at the start when off. The knob slides on the quick
 * spring and the gradient fades in under it. It takes no touches itself: the row it sits in is
 * the touch target and sets [isOn].
 */
class Toggle(context: Context, private val theme: Theme, clock: FrameClock, on: Boolean) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val offTrack = theme.rounded(theme.palette.emptyMark, Metrics.CORNER_PILL)
    private val onTrack = theme.gradient(Metrics.CORNER_PILL)

    /** 0 off, 1 on; the spring may pass either end a little. */
    private val shown = AnimatedValue(clock, if (on) 1f else 0f, threshold = 0.002f) { invalidate() }

    var isOn: Boolean = on
        set(value) {
            if (field == value) return
            field = value
            shown.animateTo(if (value) 1f else 0f, Motion.QUICK)
        }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) =
        setMeasuredDimension(theme.dp(WIDTH), theme.dp(HEIGHT))

    override fun onDraw(canvas: Canvas) {
        val t = shown.value
        offTrack.setBounds(0, 0, width, height)
        offTrack.draw(canvas)
        onTrack.setBounds(0, 0, width, height)
        onTrack.alpha = (t.coerceIn(0f, 1f) * 255).toInt()
        onTrack.draw(canvas)
        val radius = height / 2f - theme.dp(KNOB_INSET)
        val from = height / 2f
        val to = width - height / 2f
        val offKnob = if (theme.isDark) theme.palette.textSecond else KNOB
        paint.color = blend(offKnob, KNOB, t.coerceIn(0f, 1f))
        canvas.drawCircle(from + (to - from) * t, height / 2f, radius, paint)
    }

    override fun getAccessibilityClassName(): CharSequence = android.widget.Switch::class.java.name

    private companion object {
        const val WIDTH = 48
        const val HEIGHT = 28
        const val KNOB_INSET = 3f
        const val KNOB = 0xFFFFFFFF.toInt()
    }
}
