package com.calmted.biblebyheart.ui

import android.content.Context
import android.text.InputType
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.ui.kit.Button
import com.calmted.biblebyheart.ui.kit.Card
import com.calmted.biblebyheart.ui.kit.Input
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.kit.ListRow
import com.calmted.biblebyheart.ui.motion.AnimatedValue
import com.calmted.biblebyheart.ui.motion.DragGesture
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Motion
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * A screen that shows the approved look: palette, type, shapes and one spring-driven card, in
 * light and dark following the system. Every value comes from [theme]. The appearance row calls
 * [onOpen], to try a screen transition.
 */
class DesignPreview(
    context: Context,
    private val theme: Theme,
    private val onOpen: () -> Unit,
) : ScrollView(context) {

    private val p = theme.palette
    private val clock = FrameClock.forApp()

    /** The column's blocks, top to bottom: they arrive one after another. */
    val parts: List<View>

    init {
        id = R.id.preview_scroll
        setBackgroundColor(p.background)
        isFillViewport = true
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(
                dp(Metrics.SCREEN_EDGE), dp(48), dp(Metrics.SCREEN_EDGE), dp(Metrics.SPACE_XXXL),
            )
        }
        column.addView(text(R.string.preview_today, TextStyle.OVERLINE, p.textSecond))
        column.addView(text(R.string.preview_title, TextStyle.TITLE), spaced(Metrics.SPACE_XS))
        column.addView(week(), spaced(Metrics.SPACE_L))
        column.addView(dueCard(), spaced(Metrics.SPACE_XXL))
        column.addView(passageCard(), spaced(Metrics.SPACE_L))
        column.addView(repeatCard(), spaced(Metrics.SPACE_M))
        column.addView(
            text(R.string.preview_typing_label, TextStyle.OVERLINE, p.textSecond),
            spaced(Metrics.SPACE_XXL),
        )
        column.addView(input(), spaced(Metrics.SPACE_S))
        column.addView(button(R.string.preview_add_passage, Button.Kind.SECONDARY), spaced(Metrics.SPACE_L))
        column.addView(settingsCard(), spaced(Metrics.SPACE_XXL))
        addView(column)
        parts = (0 until column.childCount).map(column::getChildAt)
    }

    private fun text(text: Int, style: TextStyle, color: Int = p.text) =
        Label(context, theme, style, color).apply { setText(text) }

    /** Seven days, the trained ones filled; today is ringed. */
    private fun week(): View {
        val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        val days = context.resources.getStringArray(R.array.preview_week_days)
        val trained = listOf(true, true, false, true, true, true, false)
        days.forEachIndexed { i, day ->
            val today = i == 4
            val cell = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
            }
            val dot = View(context).apply {
                background = (if (trained[i]) theme.gradient() else GradientDrawable().apply {
                    setColor(p.emptyMark)
                }).apply {
                    shape = GradientDrawable.OVAL
                    if (today) setStroke(dp(Metrics.OUTLINE), p.text)
                }
            }
            cell.addView(dot, LinearLayout.LayoutParams(dp(28), dp(28)))
            cell.addView(TextView(context).apply {
                text = day
                gravity = Gravity.CENTER_HORIZONTAL
                if (today) theme.style(this, TextStyle.CAPTION_STRONG)
                else theme.style(this, TextStyle.CAPTION, p.textSecond)
            }, spaced(Metrics.SPACE_S))
            row.addView(cell, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        }
        return row
    }

    /** The likely next action, in front: what is due, and one button to train it. */
    private fun dueCard(): View {
        val card = Card(context, theme)
        card.addView(text(R.string.preview_due, TextStyle.HEADING))
        card.addView(
            text(R.string.preview_due_detail, TextStyle.BODY, p.textSecond),
            spaced(Metrics.SPACE_XS),
        )
        card.addView(button(R.string.preview_train, Button.Kind.PRIMARY), spaced(Metrics.SPACE_L))
        return card
    }

    /** A passage card that follows a horizontal drag and springs back when let go. */
    private fun passageCard(): View {
        val card = Card(context, theme)
        val head = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(
            text(R.string.preview_address, TextStyle.BODY_STRONG, p.accent),
            LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f),
        )
        head.addView(levelDots(level = 3))
        card.addView(head)
        card.addView(text(R.string.preview_verse, TextStyle.SCRIPTURE), spaced(Metrics.SPACE_M))
        val chips = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        chips.addView(chip(R.string.preview_tag_gospel))
        chips.addView(chip(R.string.preview_tag_love), LinearLayout.LayoutParams(
            LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT,
        ).apply { marginStart = dp(Metrics.SPACE_S) })
        card.addView(chips, spaced(Metrics.SPACE_L))

        val offset = AnimatedValue(clock, 0f, threshold = 0.5f) { card.translationX = it }
        lateinit var drag: DragGesture
        drag = DragGesture(
            DragGesture.Axis.HORIZONTAL,
            ViewConfiguration.get(context).scaledTouchSlop.toFloat(),
            offset,
        ) { velocity -> offset.animateTo(0f, Motion.MOVE, velocity) }
        val frame = object : FrameLayout(context) {
            override fun onInterceptTouchEvent(event: MotionEvent): Boolean =
                drag.onTouchEvent(event, this).let { drag.isDragging }

            override fun onTouchEvent(event: MotionEvent): Boolean =
                drag.onTouchEvent(event, this)
        }
        frame.addView(card)
        return frame
    }

    /** Five levels as five short bars; the reached ones in the accent. */
    private fun levelDots(level: Int): View {
        val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        for (i in 1..5) {
            row.addView(View(context).apply {
                background = if (i <= level) theme.gradient(2f) else theme.rounded(p.emptyMark, 2f)
            }, LinearLayout.LayoutParams(dp(14), dp(4)).apply { if (i > 1) marginStart = dp(3) })
        }
        return row
    }

    /** Guidance instead of a count: a passage that needs repeating, in a warm color. */
    private fun repeatCard(): View {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val edge = dp(Metrics.SCREEN_EDGE)
            setPadding(edge, dp(Metrics.SPACE_L), edge, dp(Metrics.SPACE_L))
            background = theme.rounded(p.surface, Metrics.CORNER)
        }
        row.addView(View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(p.attention)
            }
        }, LinearLayout.LayoutParams(dp(10), dp(10)))
        val texts = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(text(R.string.preview_repeat_address, TextStyle.BODY_STRONG))
        texts.addView(text(R.string.preview_repeat, TextStyle.BODY, p.attention))
        row.addView(texts, LinearLayout.LayoutParams(
            0, LayoutParams.WRAP_CONTENT, 1f,
        ).apply { marginStart = dp(Metrics.SPACE_M) })
        return row
    }

    private fun chip(text: Int) = text(text, TextStyle.CAPTION, p.textSecond).apply {
        setPadding(dp(Metrics.SPACE_M), dp(Metrics.SPACE_XS), dp(Metrics.SPACE_M), dp(Metrics.SPACE_XS))
        background = theme.rounded(p.background, Metrics.CORNER_PILL)
    }

    private fun input() = Input(context, theme, TextStyle.SCRIPTURE_INPUT).apply {
        id = R.id.preview_input
        setText(R.string.preview_typed)
        inputType = inputType or InputType.TYPE_TEXT_FLAG_MULTI_LINE
    }

    private fun button(text: Int, kind: Button.Kind) =
        Button(context, theme, clock, kind).apply { setText(text) }

    /** Rows as settings will list them: one with a line under it, one that cannot be used. */
    private fun settingsCard(): View {
        val card = Card(context, theme).apply {
            setPadding(0, dp(Metrics.SPACE_S), 0, dp(Metrics.SPACE_S))
            clipToOutline = true
        }
        card.addView(ListRow(context, theme).apply {
            title = context.getString(R.string.preview_row_appearance)
            subtitle = context.getString(R.string.preview_row_appearance_detail)
            setOnClickListener { onOpen() }
        })
        card.addView(ListRow(context, theme).apply {
            title = context.getString(R.string.preview_row_sync)
            subtitle = context.getString(R.string.preview_row_sync_detail)
            setOnClickListener {}
            isEnabled = false
        })
        return card
    }

    private fun spaced(topDp: Int) = LinearLayout.LayoutParams(
        LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT,
    ).apply { topMargin = dp(topDp) }

    private fun dp(value: Int): Int = theme.dp(value)
}
