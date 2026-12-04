package com.calmted.biblebyheart.ui.motion

import org.junit.Assert.assertEquals
import org.junit.Test

class VelocityEstimatorTest {
    private val estimator = VelocityEstimator()

    /** Adds a sample every 8 ms for [count] samples from [startMs], moving [perMs] per ms. */
    private fun steady(count: Int, perMs: Float, startMs: Long = 0L, startPosition: Float = 0f) {
        for (i in 0 until count) {
            val ms = startMs + i * 8L
            estimator.add(ms * MILLI, startPosition + (ms - startMs) * perMs)
        }
    }

    @Test
    fun aSteadyMoveGivesItsSpeedPerSecond() {
        steady(count = 10, perMs = 2f)
        assertEquals(2000f, estimator.velocity(72 * MILLI), 0.5f)
    }

    @Test
    fun movingBackwardGivesANegativeSpeed() {
        steady(count = 10, perMs = -1.5f)
        assertEquals(-1500f, estimator.velocity(72 * MILLI), 0.5f)
    }

    @Test
    fun onlyTheLastHundredMillisecondsCount() {
        steady(count = 13, perMs = 5f)
        // A slow stretch longer than the window replaces the fast start.
        steady(count = 15, perMs = 1f, startMs = 104L, startPosition = 520f)
        assertEquals(1000f, estimator.velocity(216 * MILLI), 0.5f)
    }

    @Test
    fun jitterIsSmoothedOut() {
        for (i in 0 until 12) {
            val jitter = if (i % 2 == 0) 3f else -3f
            estimator.add(i * 8L * MILLI, i * 8f + jitter)
        }
        assertEquals(1000f, estimator.velocity(88 * MILLI), 120f)
    }

    @Test
    fun aFingerThatRestedBeforeLiftingHasNoSpeed() {
        steady(count = 10, perMs = 2f)
        assertEquals(0f, estimator.velocity((72 + 41) * MILLI), 0f)
        assertEquals(2000f, estimator.velocity((72 + 39) * MILLI), 0.5f)
    }

    @Test
    fun fewerThanTwoSamplesHaveNoSpeed() {
        assertEquals(0f, estimator.velocity(0L), 0f)
        estimator.add(0L, 50f)
        assertEquals(0f, estimator.velocity(0L), 0f)
    }

    @Test
    fun samplesAtTheSameMomentHaveNoSpeed() {
        estimator.add(10 * MILLI, 0f)
        estimator.add(10 * MILLI, 40f)
        assertEquals(0f, estimator.velocity(10 * MILLI), 0f)
    }

    @Test
    fun clearForgetsEarlierSamples() {
        steady(count = 10, perMs = 2f)
        estimator.clear()
        estimator.add(100 * MILLI, 0f)
        assertEquals(0f, estimator.velocity(100 * MILLI), 0f)
    }

    @Test
    fun moreSamplesThanItKeepsStillGiveTheSpeed() {
        steady(count = 50, perMs = 0.5f)
        assertEquals(500f, estimator.velocity(392 * MILLI), 0.5f)
    }

    private companion object {
        const val MILLI = 1_000_000L
    }
}
