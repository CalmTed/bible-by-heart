package com.calmted.biblebyheart.address

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.Drawable
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import com.calmted.biblebyheart.address.AddressPick.Mark
import com.calmted.biblebyheart.ui.kit.PressScale
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * One round cell of a [PickerGrid]: a book, chapter or verse named by [label], read out as
 * [description]. An end of the pick is filled with the gradient and its label bold, a verse
 * inside the pick ringed. The label shrinks with the cell, so a small cell still holds it.
 */
class PickerCell(
    context: Context,
    private val theme: Theme,
    clock: FrameClock,
    label: String,
    description: String,
    onTap: () -> Unit,
) : View(context) {
    private val press = PressScale(this, clock, ViewConfiguration.get(context).scaledTouchSlop.toFloat())
    private val bodySize = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_SP, theme.textSp(TextStyle.BODY), resources.displayMetrics,
    )
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }
    private var fill: Drawable? = null

    var label: String = label
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    var mark: Mark = Mark.NONE
        set(value) {
            if (field == value) return
            field = value
            fill = when (value) {
                Mark.END -> theme.gradient(Metrics.CORNER_PILL)
                Mark.INSIDE -> theme.gradientOutline(Metrics.CORNER_PILL)
                Mark.NONE -> null
            }
            isSelected = value != Mark.NONE
            invalidate()
        }

    init {
        contentDescription = description
        isClickable = true
        isFocusable = true
        setOnClickListener { onTap() }
    }

    override fun onDraw(canvas: Canvas) {
        val inset = width * INSET
        fill?.let {
            it.setBounds(inset.toInt(), inset.toInt(), (width - inset).toInt(), (height - inset).toInt())
            it.draw(canvas)
        }
        paint.color = if (mark == Mark.END) theme.palette.onAccent else theme.palette.text
        paint.typeface = theme.typeface(if (mark == Mark.END) TextStyle.Font.SANS_BOLD else TextStyle.Font.SANS)
        paint.textSize = minOf(bodySize, height * TEXT_SHARE)
        val room = width * LABEL_WIDTH
        val wide = paint.measureText(label)
        if (wide > room) paint.textSize *= room / wide
        val baseline = height / 2f - (paint.descent() + paint.ascent()) / 2f
        canvas.drawText(label, width / 2f, baseline, paint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        press.onTouchEvent(event)
        return super.onTouchEvent(event)
    }

    /** The platform clicks through here from its own touch handling, called above. */
    override fun performClick(): Boolean = super.performClick()

    override fun getAccessibilityClassName(): CharSequence = android.widget.Button::class.java.name

    private companion object {
        /** The ring and fill stay this share of the cell inside its edge, so neighbours never touch. */
        const val INSET = 0.04f

        /** The label's height as a share of the cell's, at most the body text's size. */
        const val TEXT_SHARE = 0.36f

        /** The widest a label may be, as a share of the cell's width. */
        const val LABEL_WIDTH = 0.84f
    }
}
