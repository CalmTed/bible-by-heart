package com.calmted.biblebyheart.ui

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.ui.motion.AnimatedValue
import com.calmted.biblebyheart.ui.motion.DragGesture
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.motion.Spring

/**
 * A screen that shows a proposed look: palette, type, shapes and one spring-driven card, in
 * light and dark following the system. It is the approved reference for the look, and holds its
 * values itself until the theme takes them over.
 */
class DesignPreview(context: Context) : ScrollView(context) {

    private data class Palette(
        val background: Int,
        val surface: Int,
        val text: Int,
        val textSecond: Int,
        /** Accent for text and small marks on the background and surfaces. */
        val accent: Int,
        val gradientTop: Int,
        val gradientBottom: Int,
        val attention: Int,
    )

    private val light = Palette(
        background = Color.rgb(0xE0, 0xEE, 0xE0),
        surface = Color.rgb(0xD0, 0xDD, 0xD0),
        text = Color.rgb(0x32, 0x39, 0x33),
        textSecond = Color.rgb(0x6F, 0x76, 0x70),
        accent = Color.rgb(0x3F, 0x8A, 0x1C),
        gradientTop = Color.rgb(0xE7, 0xDF, 0x0B),
        gradientBottom = Color.rgb(0x7F, 0xDE, 0x34),
        attention = Color.rgb(0xC2, 0x5A, 0x3A),
    )

    private val dark = Palette(
        background = Color.rgb(0x27, 0x2A, 0x27),
        surface = Color.rgb(0x2C, 0x30, 0x2C),
        text = Color.rgb(0xEC, 0xEC, 0xEC),
        textSecond = Color.rgb(0xA0, 0xA0, 0xA0),
        accent = Color.rgb(0x1A, 0x9E, 0x37),
        gradientTop = Color.rgb(0x1A, 0x9E, 0x37),
        gradientBottom = Color.rgb(0x1A, 0x86, 0x9E),
        attention = Color.rgb(0xE5, 0x63, 0x3B),
    )

    private val isDark = context.resources.configuration.uiMode and
        Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    private val p = if (isDark) dark else light

    private val sans = Typeface.create("sans-serif", Typeface.NORMAL)
    private val sansMedium = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    private val sansBold = Typeface.create("sans-serif", Typeface.BOLD)
    private val serif = Typeface.create(Typeface.SERIF, Typeface.NORMAL)

    private val clock = FrameClock.forApp()

    init {
        setBackgroundColor(p.background)
        isFillViewport = true
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(48), dp(20), dp(32))
        }
        column.addView(label(R.string.preview_today))
        column.addView(title(R.string.preview_title), spaced(4))
        column.addView(week(), spaced(16))
        column.addView(dueCard(), spaced(24))
        column.addView(passageCard(), spaced(16))
        column.addView(repeatCard(), spaced(12))
        column.addView(label(R.string.preview_typing_label), spaced(28))
        column.addView(input(), spaced(8))
        column.addView(secondaryButton(R.string.preview_add_passage), spaced(16))
        addView(column)
    }

    private fun label(text: Int) = TextView(context).apply {
        setText(text)
        typeface = sansMedium
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        letterSpacing = 0.06f
        setTextColor(p.textSecond)
        isAllCaps = true
    }

    private fun title(text: Int) = TextView(context).apply {
        setText(text)
        typeface = sansBold
        isAllCaps = true
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
        setTextColor(p.text)
    }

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
                background = (if (trained[i]) gradient() else GradientDrawable().apply {
                    setColor(p.surface)
                }).apply {
                    shape = GradientDrawable.OVAL
                    if (today) setStroke(dp(2), p.text)
                }
            }
            cell.addView(dot, LinearLayout.LayoutParams(dp(28), dp(28)))
            cell.addView(TextView(context).apply {
                text = day
                gravity = Gravity.CENTER_HORIZONTAL
                typeface = if (today) sansMedium else sans
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setTextColor(if (today) p.text else p.textSecond)
            }, spaced(6))
            row.addView(cell, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        }
        return row
    }

    /** The likely next action, in front: what is due, and one button to train it. */
    private fun dueCard(): View {
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(20))
            background = rounded(p.surface, CARD_RADIUS)
        }
        card.addView(TextView(context).apply {
            setText(R.string.preview_due)
            typeface = sansMedium
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            setTextColor(p.text)
        })
        card.addView(TextView(context).apply {
            setText(R.string.preview_due_detail)
            typeface = sans
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTextColor(p.textSecond)
        }, spaced(4))
        card.addView(primaryButton(R.string.preview_train), spaced(16))
        return card
    }

    /** A passage card that follows a horizontal drag and springs back when let go. */
    private fun passageCard(): View {
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(20))
            background = rounded(p.surface, CARD_RADIUS)
        }
        val head = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(TextView(context).apply {
            setText(R.string.preview_address)
            typeface = sansMedium
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTextColor(p.accent)
        }, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        head.addView(levelDots(level = 3))
        card.addView(head)
        card.addView(TextView(context).apply {
            setText(R.string.preview_verse)
            typeface = serif
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
            setLineSpacing(0f, 1.4f)
            setTextColor(p.text)
        }, spaced(10))
        val chips = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        chips.addView(chip(R.string.preview_tag_gospel))
        chips.addView(chip(R.string.preview_tag_love), LinearLayout.LayoutParams(
            LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT,
        ).apply { marginStart = dp(8) })
        card.addView(chips, spaced(14))

        val offset = AnimatedValue(clock, 0f, threshold = 0.5f) { card.translationX = it }
        lateinit var drag: DragGesture
        drag = DragGesture(
            DragGesture.Axis.HORIZONTAL,
            ViewConfiguration.get(context).scaledTouchSlop.toFloat(),
            offset,
        ) { velocity -> offset.animateTo(0f, SETTLE, velocity) }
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
                background = if (i <= level) gradient().apply { cornerRadius = dp(2).toFloat() }
                    else rounded(p.background, 2f)
            }, LinearLayout.LayoutParams(dp(14), dp(4)).apply { if (i > 1) marginStart = dp(3) })
        }
        return row
    }

    /** Guidance instead of a count: a passage that needs repeating, in a warm color. */
    private fun repeatCard(): View {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(16), dp(20), dp(16))
            background = rounded(p.surface, CARD_RADIUS)
        }
        row.addView(View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(p.attention)
            }
        }, LinearLayout.LayoutParams(dp(10), dp(10)))
        val texts = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(TextView(context).apply {
            setText(R.string.preview_repeat_address)
            typeface = sansMedium
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTextColor(p.text)
        })
        texts.addView(TextView(context).apply {
            setText(R.string.preview_repeat)
            typeface = sans
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(p.attention)
        })
        row.addView(texts, LinearLayout.LayoutParams(
            0, LayoutParams.WRAP_CONTENT, 1f,
        ).apply { marginStart = dp(14) })
        return row
    }

    private fun chip(text: Int) = TextView(context).apply {
        setText(text)
        typeface = sans
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        setTextColor(p.textSecond)
        setPadding(dp(12), dp(5), dp(12), dp(5))
        background = rounded(p.background, 100f)
    }

    private fun input() = EditText(context).apply {
        setText(R.string.preview_typed)
        typeface = serif
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        setLineSpacing(0f, 1.25f)
        setTextColor(p.text)
        setHintTextColor(p.textSecond)
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        setPadding(dp(16), dp(14), dp(16), dp(14))
        background = gradientOutline(INPUT_RADIUS)
        isFocusable = false
    }

    private fun primaryButton(text: Int) = TextView(context).apply {
        setText(text)
        typeface = sansMedium
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
        setTextColor(p.text)
        gravity = Gravity.CENTER
        minHeight = dp(52)
        background = gradient().apply { cornerRadius = dp(CARD_RADIUS.toInt()).toFloat() }
    }

    private fun secondaryButton(text: Int) = TextView(context).apply {
        setText(text)
        typeface = sansMedium
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
        setTextColor(p.text)
        gravity = Gravity.CENTER
        minHeight = dp(52)
        background = gradientOutline(CARD_RADIUS)
    }

    /** The accent gradient, running top to bottom. */
    private fun gradient() = GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM,
        intArrayOf(p.gradientTop, p.gradientBottom),
    )

    /** A two-pixel gradient ring around a surface-colored inside. */
    private fun gradientOutline(radiusDp: Float): LayerDrawable {
        val ring = dp(2)
        val outer = gradient().apply { cornerRadius = radiusDp * resources.displayMetrics.density }
        val inner = rounded(p.surface, radiusDp - 2f)
        return LayerDrawable(arrayOf(outer, inner)).apply {
            setLayerInset(1, ring, ring, ring, ring)
        }
    }

    private fun rounded(color: Int, radiusDp: Float) = GradientDrawable().apply {
        cornerRadius = radiusDp * resources.displayMetrics.density
        setColor(color)
    }

    private fun spaced(topDp: Int) = LinearLayout.LayoutParams(
        LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT,
    ).apply { topMargin = dp(topDp) }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density + 0.5f).toInt()

    private companion object {
        const val CARD_RADIUS = 20f
        const val INPUT_RADIUS = 22f

        /** The spring a let-go card returns on: quick, with a trace of overshoot. */
        val SETTLE = Spring(stiffness = 380f, dampingRatio = 0.8f)
    }
}
