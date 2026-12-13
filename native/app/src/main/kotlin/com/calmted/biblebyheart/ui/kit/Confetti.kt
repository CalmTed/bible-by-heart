package com.calmted.biblebyheart.ui.kit

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Motion
import com.calmted.biblebyheart.ui.theme.Theme
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * A layer over a screen that bursts confetti in the theme's colors. It takes no touches, so what
 * is under it works while the pieces fly, and it draws only while a burst is in the air.
 */
class Confetti(context: Context, private val theme: Theme, private val clock: FrameClock) : View(context) {

    private class Piece(
        var x: Float,
        var y: Float,
        var speedX: Float,
        var speedY: Float,
        var angle: Float,
        val spin: Float,
        val width: Float,
        val height: Float,
        val color: Int,
        var age: Float = 0f,
    )

    private val pieces = ArrayList<Piece>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var lastFrame = 0L
    private val colors = theme.palette.let { listOf(it.gradientTop, it.gradientBottom, it.accent, it.attention) }

    private val frame = FrameClock.Listener { now ->
        val seconds = if (lastFrame == 0L) 0f else ((now - lastFrame) / 1e9f).coerceAtMost(MAX_STEP)
        lastFrame = now
        step(seconds)
        invalidate()
        if (pieces.isEmpty()) stop()
    }

    init {
        isClickable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    /** Throws [PIECES] pieces up and out from ([x], [y]), in this layer's pixels. */
    fun burst(x: Float, y: Float, random: Random = Random.Default) {
        val idle = pieces.isEmpty()
        repeat(PIECES) {
            val direction = Math.toRadians(-90.0 + (random.nextDouble() * 2 - 1) * SPREAD_DEGREES)
            val speed = theme.dp(Motion.CONFETTI_SPEED) * (0.35f + 0.65f * random.nextFloat())
            val width = theme.dp(5f + 5f * random.nextFloat())
            pieces += Piece(
                x = x, y = y,
                speedX = (cos(direction) * speed).toFloat(),
                speedY = (sin(direction) * speed).toFloat(),
                angle = random.nextFloat() * 360f,
                spin = (random.nextFloat() * 2 - 1) * MAX_SPIN,
                width = width,
                height = width * (0.4f + 0.3f * random.nextFloat()),
                color = colors[random.nextInt(colors.size)],
            )
        }
        if (idle) {
            lastFrame = 0L
            clock.add(frame)
        }
    }

    /**
     * Throws a burst from where the finger touched [view], or from its middle when no finger did;
     * [view] lies in the same window as this layer.
     */
    fun burstFrom(view: View, touch: TouchPoint) {
        val at = IntArray(2)
        val origin = IntArray(2)
        view.getLocationInWindow(at)
        getLocationInWindow(origin)
        val (x, y) = touch.take(view.width, view.height)
        burst(at[0] - origin[0] + x, at[1] - origin[1] + y)
    }

    private fun step(seconds: Float) {
        val drag = exp(-Motion.CONFETTI_DRAG * seconds)
        val gravity = theme.dp(Motion.CONFETTI_GRAVITY)
        val iterator = pieces.iterator()
        while (iterator.hasNext()) {
            val piece = iterator.next()
            piece.age += seconds
            piece.speedX *= drag
            piece.speedY = piece.speedY * drag + gravity * seconds
            piece.x += piece.speedX * seconds
            piece.y += piece.speedY * seconds
            piece.angle += piece.spin * seconds
            if (piece.age >= Motion.CONFETTI_LIFE || piece.y > height + piece.width) iterator.remove()
        }
    }

    private fun stop() {
        clock.remove(frame)
        lastFrame = 0L
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        pieces.clear()
        stop()
    }

    override fun onDraw(canvas: Canvas) {
        val fadeFrom = Motion.CONFETTI_LIFE * (1 - Motion.CONFETTI_FADE)
        for (piece in pieces) {
            val fade = ((Motion.CONFETTI_LIFE - piece.age) / (Motion.CONFETTI_LIFE - fadeFrom)).coerceIn(0f, 1f)
            paint.color = piece.color
            paint.alpha = (255 * fade).toInt()
            canvas.save()
            canvas.translate(piece.x, piece.y)
            canvas.rotate(piece.angle)
            // Turning about its long side, a piece looks narrower and wider as it falls.
            val turn = cos(Math.toRadians(piece.angle * 2.0)).toFloat()
            canvas.drawRect(-piece.width / 2, -piece.height * turn / 2, piece.width / 2, piece.height * turn / 2, paint)
            canvas.restore()
        }
    }

    companion object {
        /** Pieces in one burst. */
        const val PIECES = 90

        /** How far from straight up a piece may leave, either way, in degrees. */
        private const val SPREAD_DEGREES = 55.0

        /** The fastest a piece turns, in degrees per second. */
        private const val MAX_SPIN = 720f

        /** The longest step one frame moves the pieces, in seconds, so a stalled frame does not throw them off. */
        private const val MAX_STEP = 0.05f
    }
}
