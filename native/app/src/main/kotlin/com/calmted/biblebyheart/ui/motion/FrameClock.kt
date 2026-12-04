package com.calmted.biblebyheart.ui.motion

import android.view.Choreographer

/**
 * Drives every running animation from the display's frames. Animations add themselves as
 * listeners while they move and remove themselves when they settle; the clock asks for a
 * frame only while it has listeners, so an idle screen costs nothing.
 *
 * Used on the main thread only. [requestFrame] asks for one call of [doFrame] at the next
 * frame; [nowNanos] is the clock the frame times come from.
 */
class FrameClock(
    private val requestFrame: () -> Unit,
    val nowNanos: () -> Long,
) {
    /** Called once per frame with the frame's time, in [nowNanos]'s time base. */
    fun interface Listener {
        fun onFrame(frameTimeNanos: Long)
    }

    private val listeners = LinkedHashSet<Listener>()
    private var frameRequested = false

    fun add(listener: Listener) {
        listeners.add(listener)
        if (!frameRequested) {
            frameRequested = true
            requestFrame()
        }
    }

    fun remove(listener: Listener) {
        listeners.remove(listener)
    }

    /**
     * Runs one frame for the listeners present when it starts. A listener removed before its
     * turn is skipped; a listener added during the frame waits for the next one, unless it was
     * already present at the start and is only removed and added again before its turn.
     */
    fun doFrame(frameTimeNanos: Long) {
        frameRequested = false
        for (listener in listeners.toList()) {
            if (listener in listeners) listener.onFrame(frameTimeNanos)
        }
        if (listeners.isNotEmpty() && !frameRequested) {
            frameRequested = true
            requestFrame()
        }
    }

    companion object {
        /**
         * The clock the app uses: frames from the main thread's [Choreographer], whose frame
         * times are in the [System.nanoTime] time base.
         */
        fun forApp(): FrameClock {
            val choreographer = Choreographer.getInstance()
            lateinit var clock: FrameClock
            val callback = Choreographer.FrameCallback { clock.doFrame(it) }
            clock = FrameClock({ choreographer.postFrameCallback(callback) }, System::nanoTime)
            return clock
        }
    }
}
