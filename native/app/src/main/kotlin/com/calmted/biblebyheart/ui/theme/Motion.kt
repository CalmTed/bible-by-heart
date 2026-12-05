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
}
