package com.calmted.biblebyheart.training

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Typeface
import android.text.InputType
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.inputmethod.EditorInfo
import com.calmted.biblebyheart.ui.kit.Input
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * The field a passage is typed into, in scripture's style, its lines wrapping. The letters from
 * [showUnfit]'s offset on are quiet over a dotted amber line: they do not fit the passage. The
 * letter [showHint] names stands in bold amber.
 * The keyboard's action key stays on the keyboard's own row and asks the owner to [onEnter].
 */
class TypingField(context: Context, private val theme: Theme, onEnter: () -> Unit) : Input(context, theme, TextStyle.SCRIPTURE) {
    private var unfitFrom = -1
    private val quiet = ForegroundColorSpan(theme.palette.textSecond)
    private val hintColor = ForegroundColorSpan(theme.palette.accent)
    private val hintWeight = StyleSpan(Typeface.BOLD)
    private val dots = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = theme.dp(DOT)
        strokeCap = Paint.Cap.ROUND
        color = theme.palette.accent
        pathEffect = DashPathEffect(floatArrayOf(0f, theme.dp(DOT_STEP)), 0f)
    }

    init {
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        imeOptions = EditorInfo.IME_ACTION_DONE
        // After the input type, which makes the field one line: the text wraps, and Enter stays the action key.
        setHorizontallyScrolling(false)
        maxLines = Int.MAX_VALUE
        setOnEditorActionListener { _, _, _ ->
            onEnter()
            true
        }
    }

    /** Sets the letter at [at] in bold amber, the passage's next letter given after a check; null sets none. */
    fun showHint(at: Int?) {
        val text = text ?: return
        text.removeSpan(hintColor)
        text.removeSpan(hintWeight)
        if (at == null || at !in 0 until text.length) return
        text.setSpan(hintColor, at, at + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        text.setSpan(hintWeight, at, at + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }

    /** Marks the text from [from] to its end as not fitting; [from] at the end or past it marks nothing. */
    fun showUnfit(from: Int) {
        val text = text ?: return
        unfitFrom = if (from < text.length) from else -1
        text.removeSpan(quiet)
        if (unfitFrom >= 0) text.setSpan(quiet, unfitFrom, text.length, Spanned.SPAN_EXCLUSIVE_INCLUSIVE)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val layout = layout ?: return
        val end = text?.length ?: return
        if (unfitFrom !in 0 until end) return
        val first = layout.getLineForOffset(unfitFrom)
        val last = layout.getLineForOffset(end)
        val left = compoundPaddingLeft.toFloat()
        val top = extendedPaddingTop.toFloat()
        for (line in first..last) {
            val from = if (line == first) layout.getPrimaryHorizontal(unfitFrom) else layout.getLineLeft(line)
            val to = if (line == last) layout.getPrimaryHorizontal(end) else layout.getLineRight(line)
            if (to <= from) continue
            val y = top + layout.getLineBaseline(line) + paint.descent() * BASELINE_SHARE
            canvas.drawLine(left + from, y, left + to, y, dots)
        }
    }

    companion object {
        /** The dots' size and the step from one to the next, in dp. */
        private const val DOT = 2f
        private const val DOT_STEP = 4f

        /** How far between the baseline and the lowest letters the dotted line stands. */
        private const val BASELINE_SHARE = 0.6f
    }
}
