package com.calmted.biblebyheart.passages

import android.content.Context
import android.text.TextUtils
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.LinearLayout
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.kit.PressScale
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * One saved passage in the passage list: its address, and its text under it on one line, or
 * whole when the person asked for it. A card is shown again for another passage through [show],
 * so the list reuses the cards that scroll out of sight.
 */
class PassageCard(context: Context, theme: Theme, clock: FrameClock) : LinearLayout(context) {
    private val press = PressScale(this, clock, ViewConfiguration.get(context).scaledTouchSlop.toFloat())
    private val title = Label(context, theme, TextStyle.BODY_STRONG, theme.palette.accent)
    private val text = Label(context, theme, TextStyle.SCRIPTURE).apply { ellipsize = TextUtils.TruncateAt.END }

    /** The passage the card shows; null until [show] is called. */
    var passage: ListedPassage? = null
        private set

    init {
        orientation = VERTICAL
        val edge = theme.dp(Metrics.SPACE_L)
        setPadding(edge, edge, edge, edge)
        background = theme.rounded(theme.palette.surface, Metrics.CORNER)
        isClickable = true
        isLongClickable = true
        isFocusable = true
        addView(title)
        addView(text, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = theme.dp(Metrics.SPACE_XS)
        })
    }

    fun show(passage: ListedPassage) {
        this.passage = passage
        title.text = passage.title
        text.text = passage.text
        text.visibility = if (passage.text.isEmpty()) GONE else VISIBLE
        text.maxLines = if (passage.wholeText) Int.MAX_VALUE else 1
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        press.onTouchEvent(event)
        return super.onTouchEvent(event)
    }

    /** The platform clicks through here from its own touch handling, called above. */
    override fun performClick(): Boolean = super.performClick()
}
