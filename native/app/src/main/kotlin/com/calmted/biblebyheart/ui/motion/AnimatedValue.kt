package com.calmted.biblebyheart.ui.motion

import kotlin.math.abs

/**
 * One number that moves on a spring, such as a view's offset or scale. [onChange] receives
 * every new value; the owner applies it to a view.
 *
 * Every animation is interruptible: [animateTo] while moving changes the target and keeps the
 * current value and velocity, so the motion bends toward the new target instead of jumping
 * or stopping. [snapTo] and [stop] end it on the spot.
 *
 * [threshold] is the smallest change worth showing, in the value's own units (half a pixel
 * for an offset, a small fraction for a scale). The animation settles when the value is
 * within it of the target and moves less than it per frame at 60 frames per second.
 *
 * Used on the main thread only.
 */
class AnimatedValue(
    private val clock: FrameClock,
    initial: Float,
    private val threshold: Float,
    private val onChange: (Float) -> Unit,
) {
    init {
        require(threshold > 0f) { "threshold must be positive" }
    }

    var value: Float = initial
        private set

    /** Units per second; zero when not animating. */
    var velocity: Float = 0f
        private set

    var target: Float = initial
        private set

    val isAnimating: Boolean
        get() = running

    private var spring: Spring? = null
    private var onEnd: (() -> Unit)? = null
    private var lastFrameNanos = 0L
    private var running = false

    private val listener = FrameClock.Listener { onFrame(it) }

    /**
     * Moves toward [target] on [spring], starting at the current value with [startVelocity]
     * (the current velocity unless given, for example a finger's speed on release).
     * [onEnd] runs once when the value settles on the target; an animation that is
     * interrupted by another [animateTo], [snapTo] or [stop] never calls it.
     */
    fun animateTo(
        target: Float,
        spring: Spring,
        startVelocity: Float = velocity,
        onEnd: (() -> Unit)? = null,
    ) {
        this.target = target
        this.spring = spring
        this.onEnd = onEnd
        velocity = startVelocity
        if (!running) {
            running = true
            lastFrameNanos = clock.nowNanos()
            clock.add(listener)
        }
    }

    /** Jumps to [value] at rest, ending any animation. */
    fun snapTo(value: Float) {
        stop()
        target = value
        if (this.value != value) {
            this.value = value
            onChange(value)
        }
    }

    /** Freezes the value where it is, ending any animation. */
    fun stop() {
        if (running) {
            running = false
            clock.remove(listener)
        }
        velocity = 0f
        target = value
        spring = null
        onEnd = null
    }

    private fun onFrame(frameTimeNanos: Long) {
        val spring = spring ?: return
        // A frame time can be slightly earlier than the moment the animation started, because
        // the display's frame time is taken before the frame's work runs.
        val seconds = (frameTimeNanos - lastFrameNanos).coerceAtLeast(0L) / NANOS_PER_SECOND
        lastFrameNanos = maxOf(lastFrameNanos, frameTimeNanos)
        val next = spring.step(value, velocity, target, seconds)
        val settled = abs(next.value - target) < threshold &&
            abs(next.velocity) < threshold * SETTLE_FRAMES_PER_SECOND
        if (settled) {
            val end = onEnd
            running = false
            clock.remove(listener)
            this.spring = null
            this.onEnd = null
            velocity = 0f
            if (value != target) {
                value = target
                onChange(target)
            }
            // onChange may have started a new animation, which interrupts this one.
            if (!running) end?.invoke()
        } else {
            velocity = next.velocity
            if (value != next.value) {
                value = next.value
                onChange(next.value)
            }
        }
    }

    private companion object {
        const val NANOS_PER_SECOND = 1_000_000_000.0
        const val SETTLE_FRAMES_PER_SECOND = 60f
    }
}
