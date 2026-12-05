package com.calmted.biblebyheart.passages

import android.content.Context
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.LinearLayout
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.data.PassageOrder
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.kit.PressScale
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme
import java.text.DateFormat
import java.util.Date

/**
 * One saved passage in the passage list: its address with the value the list is sorted by
 * beside it, and its text under it on one line, or whole when the person asked for it. A card
 * is shown again for another passage through [show], so the list reuses the cards that scroll
 * out of sight.
 */
class PassageCard(context: Context, theme: Theme, clock: FrameClock) : LinearLayout(context) {
    private val press = PressScale(this, clock, ViewConfiguration.get(context).scaledTouchSlop.toFloat())
    private val title = Label(context, theme, TextStyle.BODY_STRONG, theme.palette.accent)
    private val sortValue = Label(context, theme, TextStyle.CAPTION, theme.palette.textSecond).apply { maxLines = 1 }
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
        val heading = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(title, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
            addView(sortValue, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                marginStart = theme.dp(Metrics.SPACE_S)
            })
        }
        addView(heading)
        addView(text, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = theme.dp(Metrics.SPACE_XS)
        })
    }

    /** Shows [passage], with the value of it that the list is sorted by in [order]. */
    fun show(passage: ListedPassage, order: PassageOrder) {
        this.passage = passage
        title.text = passage.title
        val value = sortValueOf(passage, order)
        sortValue.text = value
        sortValue.visibility = if (value == null) GONE else VISIBLE
        text.text = passage.text
        text.visibility = if (passage.text.isEmpty()) GONE else VISIBLE
        text.maxLines = if (passage.wholeText) Int.MAX_VALUE else 1
    }

    /** What the card shows of [passage] for [order]; null for the address, which the card already shows. */
    private fun sortValueOf(passage: ListedPassage, order: PassageOrder): String? = when (order) {
        PassageOrder.ADDRESS -> null
        PassageOrder.LEVEL -> context.getString(R.string.passage_list_level, passage.level.number)
        PassageOrder.MAX_LEVEL -> context.getString(R.string.passage_list_max_level, passage.maxLevel.number)
        PassageOrder.RECENTLY_CREATED -> date(passage.createdAt)
        PassageOrder.OLDEST_TRAINED -> passage.trainedAt?.let(::date) ?: context.getString(R.string.passage_list_never_trained)
    }

    private val dateFormat = DateFormat.getDateInstance(DateFormat.MEDIUM, resources.configuration.locales[0])

    private fun date(at: Long): String = dateFormat.format(Date(at))

    override fun onTouchEvent(event: MotionEvent): Boolean {
        press.onTouchEvent(event)
        return super.onTouchEvent(event)
    }

    /** The platform clicks through here from its own touch handling, called above. */
    override fun performClick(): Boolean = super.performClick()
}
