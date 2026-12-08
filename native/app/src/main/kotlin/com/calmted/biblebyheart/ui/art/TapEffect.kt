package com.calmted.biblebyheart.ui.art

/**
 * A short animation played when a home artwork is tapped, described as plain data so the same
 * description can be played on any platform.
 *
 * While it plays, [base] is drawn in place of the still artwork, with [layers] drawn around it:
 * those marked [Layer.behind] under the base, the rest over it, in list order. Every layer is a
 * whole [Artwork] on the same canvas ([width] x [height]) that is moved, turned, scaled and faded
 * as a block. Time runs from 0 to 1 over [durationMs]; at 1 the picture must match the still
 * artwork again, so the player can switch back without a jump.
 */
class TapEffect(
    val width: Float,
    val height: Float,
    val durationMs: Int,
    val base: Artwork,
    val layers: List<Layer>,
) {
    /**
     * One moving piece. Rotation (degrees, clockwise) and scale are applied about
     * ([pivotX], [pivotY]), then the piece is moved by ([x], [y]); all in artwork units.
     */
    class Layer(
        val art: Artwork,
        val pivotX: Float,
        val pivotY: Float,
        val behind: Boolean = false,
        val alpha: Track = Track.ONE,
        val x: Track = Track.ZERO,
        val y: Track = Track.ZERO,
        val rotation: Track = Track.ZERO,
        val scaleX: Track = Track.ONE,
        val scaleY: Track = Track.ONE,
    )

    /** A value over time. Before the first key it holds the first value, after the last the last. */
    class Track(vararg keys: Key) {
        private val keys = keys.toList()

        fun at(t: Float): Float {
            if (keys.isEmpty()) return 0f
            if (t <= keys.first().t) return keys.first().v
            for (i in 1 until keys.size) {
                val b = keys[i]
                if (t <= b.t) {
                    val a = keys[i - 1]
                    val span = b.t - a.t
                    if (span <= 0f) return b.v
                    return a.v + (b.v - a.v) * b.ease.of((t - a.t) / span)
                }
            }
            return keys.last().v
        }

        companion object {
            val ZERO = Track(Key(0f, 0f))
            val ONE = Track(Key(0f, 1f))
        }
    }

    /** The value [v] reached at time [t]; [ease] shapes the way there from the previous key. */
    class Key(val t: Float, val v: Float, val ease: Ease = Ease.IN_OUT)

    /** Easing curves; the formulas are the contract for every platform that plays these effects. */
    enum class Ease {
        LINEAR, IN, OUT, IN_OUT, OUT_BACK;

        fun of(p: Float): Float = when (this) {
            LINEAR -> p
            IN -> p * p * p
            OUT -> 1f - (1f - p).let { it * it * it }
            IN_OUT -> if (p < 0.5f) 4f * p * p * p else 1f - (-2f * p + 2f).let { it * it * it } / 2f
            OUT_BACK -> {
                val c1 = 1.70158f
                val q = p - 1f
                1f + (c1 + 1f) * q * q * q + c1 * q * q
            }
        }
    }
}
