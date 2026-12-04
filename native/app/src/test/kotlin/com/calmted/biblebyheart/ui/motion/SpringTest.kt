package com.calmted.biblebyheart.ui.motion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpringTest {
    private val ratios = listOf(0.3f, 0.7f, 1f, 1.5f, 3f)

    /** Integrates the spring's equation in tiny steps, independently of the exact solution. */
    private fun integrate(spring: Spring, value: Float, velocity: Float, target: Float, seconds: Double): Spring.State {
        val steps = 200_000
        val dt = seconds / steps
        val k = spring.stiffness.toDouble()
        val c = 2.0 * spring.dampingRatio * kotlin.math.sqrt(k)
        var x = (value - target).toDouble()
        var v = velocity.toDouble()
        repeat(steps) {
            // Semi-implicit Euler: stable and accurate enough at this step size.
            v += (-k * x - c * v) * dt
            x += v * dt
        }
        return Spring.State((target + x).toFloat(), v.toFloat())
    }

    @Test
    fun exactSolutionMatchesNumericIntegrationForEveryDampingKind() {
        // Ratios just around 1 check the formulas next to the switch to the critical one.
        for (ratio in ratios + listOf(0.999f, 1.001f)) {
            val spring = Spring(stiffness = 400f, dampingRatio = ratio)
            for (seconds in listOf(0.016, 0.1, 0.35)) {
                val exact = spring.step(value = 0f, velocity = 900f, target = 100f, seconds = seconds)
                val numeric = integrate(spring, 0f, 900f, 100f, seconds)
                assertEquals("value, ratio $ratio at $seconds s", numeric.value, exact.value, 0.05f)
                assertEquals("velocity, ratio $ratio at $seconds s", numeric.velocity, exact.velocity, 0.5f)
            }
        }
    }

    @Test
    fun manyShortStepsLandWhereOneLongStepDoes() {
        for (ratio in ratios) {
            val spring = Spring(stiffness = 300f, dampingRatio = ratio)
            val long = spring.step(value = 20f, velocity = -500f, target = -40f, seconds = 0.3)
            var short = Spring.State(20f, -500f)
            repeat(18) { short = spring.step(short.value, short.velocity, -40f, seconds = 0.3 / 18) }
            assertEquals("value, ratio $ratio", long.value, short.value, 0.01f)
            assertEquals("velocity, ratio $ratio", long.velocity, short.velocity, 0.1f)
        }
    }

    @Test
    fun zeroTimeChangesNothing() {
        for (ratio in ratios) {
            val state = Spring(500f, ratio).step(value = 3f, velocity = 70f, target = 50f, seconds = 0.0)
            assertEquals(3f, state.value, 1e-4f)
            assertEquals(70f, state.velocity, 1e-3f)
        }
    }

    @Test
    fun underdampedSpringOvershootsTheTarget() {
        val spring = Spring(stiffness = 400f, dampingRatio = 0.3f)
        val highest = (1..100).maxOf { spring.step(0f, 0f, 100f, seconds = it * 0.01).value }
        assertTrue("highest value $highest", highest > 100.5f)
    }

    @Test
    fun criticalAndOverdampedSpringsApproachWithoutOvershoot() {
        for (ratio in listOf(1f, 1.00005f, 1.5f, 3f)) {
            val spring = Spring(stiffness = 400f, dampingRatio = ratio)
            val highest = (1..300).maxOf { spring.step(0f, 0f, 100f, seconds = it * 0.01).value }
            assertTrue("ratio $ratio reached $highest", highest <= 100f)
            assertEquals("ratio $ratio settles", 100f, spring.step(0f, 0f, 100f, seconds = 10.0).value, 0.01f)
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun stiffnessMustBePositive() {
        Spring(stiffness = 0f, dampingRatio = 1f)
    }

    @Test(expected = IllegalArgumentException::class)
    fun dampingRatioMustBePositive() {
        Spring(stiffness = 100f, dampingRatio = 0f)
    }
}
