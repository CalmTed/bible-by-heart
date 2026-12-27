package com.calmted.biblebyheart.passages

import android.content.Context
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.LinearLayout
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.data.PassageOrder
import com.calmted.biblebyheart.stats.startOf
import com.calmted.biblebyheart.translations.EsvCredit
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.kit.PressScale
import com.calmted.biblebyheart.ui.motion.AnimatedValue
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Motion
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme
import java.text.DateFormat
import java.time.ZoneId
import java.util.Date
import kotlin.math.roundToInt

/**
 * One saved passage in the passage list: its address with the value the list is sorted by
 * beside it, and its text under it on one line, or whole when the person asked for it. A card
 * is shown again for another passage through [show], so the list reuses the cards that scroll
 * out of sight. When the person opens or closes the whole text, the card grows or shrinks to its
 * new height on a spring; the text stays whole while it shrinks and is cut to one line at the end.
 */
class PassageCard(context: Context, theme: Theme, private val clock: FrameClock) : LinearLayout(context) {
    private val press = PressScale(this, clock, ViewConfiguration.get(context).scaledTouchSlop.toFloat())
    private val title = Label(context, theme, TextStyle.BODY_STRONG, theme.palette.accent)
    private val sortValue = Label(context, theme, TextStyle.CAPTION, theme.palette.textSecond).apply { maxLines = 1 }
    private val text = Label(context, theme, TextStyle.SCRIPTURE).apply { ellipsize = TextUtils.TruncateAt.END }

    /** The height the card shows while it grows or shrinks; null when it takes its own height. */
    private var shownHeight: AnimatedValue? = null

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
        val shown = this.passage
        this.passage = passage
        title.text = EsvCredit.named(passage.title, passage.translationId)
        val value = sortValueOf(passage, order)
        sortValue.text = value
        sortValue.visibility = if (value == null) GONE else VISIBLE
        text.text = passage.text
        text.visibility = if (passage.text.isEmpty()) GONE else VISIBLE
        val same = shown?.id == passage.id
        when {
            same && shown?.wholeText != passage.wholeText && isAttachedToWindow && height > 0 -> resize(passage.wholeText)
            same && shownHeight != null -> Unit
            else -> settle(passage.wholeText)
        }
    }

    /** Shows the whole text or one line of it at once. */
    private fun settle(whole: Boolean) {
        shownHeight?.stop()
        shownHeight = null
        text.maxLines = if (whole) Int.MAX_VALUE else 1
    }

    /** Grows or shrinks the card from its height now to the one it takes with the [whole] text or one line. */
    private fun resize(whole: Boolean) {
        val from = shownHeight?.value ?: height.toFloat()
        val running = shownHeight
        shownHeight = null
        text.maxLines = if (whole) Int.MAX_VALUE else 1
        measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
        val to = measuredHeight.toFloat()
        text.maxLines = Int.MAX_VALUE
        val value = running ?: AnimatedValue(clock, from, threshold = 0.5f) { requestLayout() }
        shownHeight = value
        value.animateTo(to, Motion.MOVE) { settle(whole) }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        val shown = shownHeight ?: return
        setMeasuredDimension(measuredWidth, shown.value.roundToInt())
    }

    /** What the card shows of [passage] for [order]; null for the address, which the card already shows. */
    private fun sortValueOf(passage: ListedPassage, order: PassageOrder): String? = when (order) {
        PassageOrder.ADDRESS -> null
        PassageOrder.LEVEL -> context.getString(R.string.passage_list_level, passage.level.number)
        PassageOrder.MAX_LEVEL -> context.getString(R.string.passage_list_max_level, passage.maxLevel.number)
        PassageOrder.RECENTLY_CREATED -> date(passage.createdAt)
        PassageOrder.OLDEST_TRAINED -> passage.trained?.let { date(startOf(it.day, ZoneId.systemDefault())) } ?: context.getString(R.string.passage_list_never_trained)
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
