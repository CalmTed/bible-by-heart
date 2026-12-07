package com.calmted.biblebyheart.ui.theme

import com.calmted.biblebyheart.ui.motion.Spring

/** The springs every animation settles on, picked by the size of what moves. */
object Motion {
    /** Small controls: fast, with a trace of overshoot. */
    val QUICK = Spring(stiffness = 700f, dampingRatio = 0.85f)

    /** Cards and screens. */
    val MOVE = Spring(stiffness = 380f, dampingRatio = 0.8f)

    /** Large settles, with no overshoot. */
    val GENTLE = Spring(stiffness = 200f, dampingRatio = 1f)

    /**
     * How far a control sinks under a finger. Small on purpose: a press happens dozens of times
     * a session, and any deeper reads as the control wobbling.
     */
    const val PRESS_SCALE = 0.96f

    /** How small an action behind a swiped row starts, growing to its size as it is uncovered. */
    const val REVEAL_SCALE = 0.8f

    /**
     * How long the cells of a heatmap take to pop in, all together, in milliseconds. The cells start
     * over the first [POP_IN_SPREAD] of it, and each takes the rest to grow past its size and settle.
     */
    const val POP_IN_MS = 1100f
    const val POP_IN_SPREAD = 0.65f

    /** How much later each row of a heatmap starts popping in than the one above, in weeks. */
    const val POP_ROW_LAG = 0.35f

    /** How far a popping cell grows past its size before it settles (a back-out curve's overshoot). */
    const val POP_OVERSHOOT = 1.7f

    /** How fast a popping cell turns opaque: fully at 1 / [POP_FADE_IN] of its pop. */
    const val POP_FADE_IN = 2.5f

    /**
     * Bars growing one after another: each grows over 1 / [GROW_SPAN] of the spring's way, each
     * [GROW_STAGGER] of it after the one before.
     */
    const val GROW_SPAN = 1.6f
    const val GROW_STAGGER = 0.15f

    /** How far below its place a number's change starts as it rises in beside it, in dp. */
    const val RISE = 18f

    /** How long a screen's own motion waits for the screen to finish moving in, in milliseconds. */
    const val AFTER_ENTER_MS = 350L

    /** How long a confetti piece flies, in seconds; it fades out over the last [CONFETTI_FADE] of it. */
    const val CONFETTI_LIFE = 2.2f
    const val CONFETTI_FADE = 0.35f

    /** The fastest a confetti piece leaves, in dp per second; each one leaves at a random share of it. */
    const val CONFETTI_SPEED = 2200f

    /** How fast confetti falls back, in dp per second squared. */
    const val CONFETTI_GRAVITY = 1200f

    /** How quickly the air slows confetti, per second: paper flutters down, it does not drop. */
    const val CONFETTI_DRAG = 2f
}
