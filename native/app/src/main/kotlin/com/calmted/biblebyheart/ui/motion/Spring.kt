package com.calmted.biblebyheart.ui.motion

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A damped spring with a mass of one, pulling a value toward its target.
 *
 * [stiffness] sets how fast it moves (the undamped angular frequency is its square root, in
 * radians per second). [dampingRatio] sets how it arrives: below 1 it overshoots and bounces,
 * 1 arrives as fast as possible without overshooting, above 1 creeps in more slowly.
 *
 * [step] solves the spring's equation exactly instead of integrating it, so the result does
 * not depend on the frame rate: one long step and many short ones land in the same place, and
 * a dropped frame never makes the motion unstable.
 */
data class Spring(val stiffness: Float, val dampingRatio: Float) {
    init {
        require(stiffness > 0f) { "stiffness must be positive" }
        require(dampingRatio > 0f) { "dampingRatio must be positive" }
    }

    /** Where a value is and how fast it moves, in units and units per second. */
    data class State(val value: Float, val velocity: Float)

    /** The state [seconds] after starting at [value] with [velocity], pulled toward [target]. */
    fun step(value: Float, velocity: Float, target: Float, seconds: Double): State {
        val x0 = (value - target).toDouble()
        val v0 = velocity.toDouble()
        val t = seconds
        val w0 = sqrt(stiffness.toDouble())
        val zeta = dampingRatio.toDouble()
        val x: Double
        val v: Double
        when {
            abs(zeta - 1.0) < CRITICAL_TOLERANCE -> {
                val b = v0 + w0 * x0
                val decay = exp(-w0 * t)
                x = (x0 + b * t) * decay
                v = b * decay - w0 * x
            }
            zeta < 1.0 -> {
                val a = zeta * w0
                val wd = w0 * sqrt(1.0 - zeta * zeta)
                val b = (v0 + a * x0) / wd
                val decay = exp(-a * t)
                val c = cos(wd * t)
                val s = sin(wd * t)
                x = decay * (x0 * c + b * s)
                v = -a * x + decay * wd * (b * c - x0 * s)
            }
            else -> {
                val root = sqrt(zeta * zeta - 1.0)
                val r1 = -w0 * (zeta - root)
                val r2 = -w0 * (zeta + root)
                val c2 = (v0 - r1 * x0) / (r2 - r1)
                val c1 = x0 - c2
                val e1 = exp(r1 * t)
                val e2 = exp(r2 * t)
                x = c1 * e1 + c2 * e2
                v = c1 * r1 * e1 + c2 * r2 * e2
            }
        }
        return State((target + x).toFloat(), v.toFloat())
    }

    private companion object {
        /** Ratios this close to 1 use the critical solution; the others divide by almost zero. */
        const val CRITICAL_TOLERANCE = 1e-4
    }
}
