package com.calmted.biblebyheart.home

import android.content.Context
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.LinearLayout
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.ui.art.Artwork
import com.calmted.biblebyheart.ui.art.ArtworkView
import com.calmted.biblebyheart.ui.art.PassagesIcon
import com.calmted.biblebyheart.ui.art.PlayIcon
import com.calmted.biblebyheart.ui.art.StatsIcon
import com.calmted.biblebyheart.ui.kit.IconButton
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.kit.PressScale
import com.calmted.biblebyheart.ui.motion.AnimatedValue
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Motion
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * Home's menu in reach of the thumb: a floating pill in the card color with Passages at the
 * left, a wide gradient Train in the middle and Stats at the right; each sinks under the finger.
 * [passages], [train] and [stats] run on a tap. The first time it is shown it rises in from
 * below the screen's edge.
 */
class HomeToolbar(
    context: Context,
    theme: Theme,
    clock: FrameClock,
    passages: () -> Unit,
    train: () -> Unit,
    stats: () -> Unit,
) : LinearLayout(context) {
    private val trainLabel = Label(context, theme, TextStyle.BUTTON).apply { setText(R.string.home_train) }

    /** The wide gradient Train button in the middle. */
    val trainButton: LinearLayout

    /** How far down it still is, as a share of the way from below the edge to its place. */
    private val rise = AnimatedValue(clock, 1f, threshold = 0.001f) { applyRise() }
    private var risen = false

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        val inset = theme.dp(INSET)
        setPadding(inset, inset, inset, inset)
        background = theme.rounded(theme.palette.surface, Metrics.CORNER_PILL)
        addView(side(context, theme, clock, PassagesIcon.of(theme.palette.text), R.string.home_passages, passages), weighted(SIDE))
        trainButton = Pressable(context, clock, train).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER
            background = theme.gradient(Metrics.CORNER_PILL)
            val icon = theme.dp(PLAY)
            addView(ArtworkView(context, PlayIcon.of(theme.palette.text), icon), LayoutParams(icon, icon))
            addView(trainLabel, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                marginStart = theme.dp(Metrics.SPACE_S)
            })
        }
        addView(trainButton, weighted(TRAIN))
        addView(side(context, theme, clock, StatsIcon.of(theme.palette.text), R.string.home_stats, stats), weighted(SIDE))
    }

    /** Names the middle button: Train, or the way to add passages when there are none to train. */
    fun showTrain(hasPassages: Boolean) {
        trainLabel.setText(if (hasPassages) R.string.home_train else R.string.home_add_passages)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (risen) return
        risen = true
        rise.animateTo(0f, Motion.MOVE)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(changed, l, t, r, b)
        applyRise()
    }

    /** Down by its own height and the room under it, so it starts wholly below the screen's edge. */
    private fun applyRise() {
        val below = (layoutParams as? ViewGroup.MarginLayoutParams)?.bottomMargin ?: 0
        translationY = rise.value * (height + below)
    }

    private fun weighted(weight: Float) = LayoutParams(0, LayoutParams.MATCH_PARENT, weight)

    /** A side item: its icon over its name. */
    private fun side(context: Context, theme: Theme, clock: FrameClock, icon: Artwork, label: Int, onPress: () -> Unit) =
        Pressable(context, clock, onPress).apply {
            orientation = VERTICAL
            gravity = Gravity.CENTER
            val side = theme.dp(IconButton.ICON)
            addView(ArtworkView(context, icon, side), LayoutParams(side, side))
            addView(
                Label(context, theme, TextStyle.CAPTION_STRONG, theme.palette.textSecond).apply { setText(label) },
                LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { topMargin = theme.dp(Metrics.SPACE_XS) },
            )
        }

    /** A part of the toolbar that acts as a button and sinks under the finger. */
    private class Pressable(context: Context, clock: FrameClock, onPress: () -> Unit) : LinearLayout(context) {
        private val press = PressScale(this, clock, ViewConfiguration.get(context).scaledTouchSlop.toFloat())

        init {
            isClickable = true
            isFocusable = true
            setOnClickListener { onPress() }
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            press.onTouchEvent(event)
            return super.onTouchEvent(event)
        }

        /** The platform clicks through here from its own touch handling, called above. */
        override fun performClick(): Boolean = super.performClick()

        override fun getAccessibilityClassName(): CharSequence = android.widget.Button::class.java.name
    }

    companion object {
        /** The toolbar's height, in dp. */
        const val HEIGHT = 72

        /** Between the pill's edge and the Train button, in dp. */
        private const val INSET = 8

        /** The play triangle's side, in dp. */
        private const val PLAY = 20

        /** Shares of the width: Train takes the most, the two sides the rest. */
        private const val TRAIN = 0.44f
        private const val SIDE = 0.28f
    }
}
