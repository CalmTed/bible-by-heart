package com.calmted.biblebyheart.ui.motion

/**
 * Estimates how fast a finger moves along one axis from its recent positions: the slope of a
 * straight line fitted (least squares) through the samples of the last [WINDOW_NANOS]. A line
 * over a short window smooths the jitter of single touch samples without lagging far behind
 * a change of speed.
 *
 * A finger that rested longer than [STOPPED_NANOS] before the moment asked about has no
 * speed: lifting it after a pause must not fling.
 */
class VelocityEstimator {
    private val times = LongArray(CAPACITY)
    private val positions = FloatArray(CAPACITY)
    private var count = 0
    private var newest = -1

    fun clear() {
        count = 0
        newest = -1
    }

    /** Records the finger at [position] at [timeNanos]; times never go backward. */
    fun add(timeNanos: Long, position: Float) {
        newest = (newest + 1) % CAPACITY
        times[newest] = timeNanos
        positions[newest] = position
        if (count < CAPACITY) count++
    }

    /** Units per second at [nowNanos], usually the time the finger lifted. */
    fun velocity(nowNanos: Long): Float {
        if (count < 2) return 0f
        val newestTime = times[newest]
        if (nowNanos - newestTime > STOPPED_NANOS) return 0f
        var n = 0
        var sumT = 0.0
        var sumP = 0.0
        var sumTT = 0.0
        var sumTP = 0.0
        for (i in 0 until count) {
            val index = (newest - i + CAPACITY) % CAPACITY
            val age = newestTime - times[index]
            if (age > WINDOW_NANOS) break
            val t = -age / NANOS_PER_SECOND
            val p = positions[index].toDouble()
            n++
            sumT += t
            sumP += p
            sumTT += t * t
            sumTP += t * p
        }
        val denominator = n * sumTT - sumT * sumT
        if (n < 2 || denominator <= 0.0) return 0f
        return ((n * sumTP - sumT * sumP) / denominator).toFloat()
    }

    private companion object {
        const val CAPACITY = 20
        const val WINDOW_NANOS = 100_000_000L
        const val STOPPED_NANOS = 40_000_000L
        const val NANOS_PER_SECOND = 1_000_000_000.0
    }
}
