package com.calmted.biblebyheart.ui.nav

import com.calmted.biblebyheart.ui.motion.AnimatedValue
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.motion.VelocityEstimator
import com.calmted.biblebyheart.ui.theme.Motion

/**
 * Which screens are on the display and how far a transition between them has come. At rest one
 * screen is there; during a transition two: [over] slides in or out above [under] on one
 * spring, its progress running from 0 (off the edge) to 1 (in place).
 *
 * Every transition can be turned around: going back while a screen comes in, or bringing a
 * screen in again while it leaves, bends the same spring toward the other end and keeps its
 * speed. A transition to a third screen settles the running one at once and starts from there.
 *
 * The system back gesture drags the top screen away with the finger ([drag]); letting go either
 * pops it ([pop]) or brings it back ([cancelDrag]), both at the finger's speed. A drag that
 * starts while the screens move catches them where they are.
 *
 * Used on the main thread only.
 */
class Stage(private val clock: FrameClock, private val host: Host) {

    /** What puts the screens' views on the display. */
    interface Host {
        /** Adds [screen]'s view above the views there, or below them when [below]. */
        fun attach(screen: Screen, below: Boolean)

        /** [screen], just attached, is opened: it comes on the display by a step of the person's. */
        fun opened(screen: Screen)

        /** Removes [screen]'s view and undoes everything [place] did to it. */
        fun detach(screen: Screen)

        /** Moves [over] to [progress] of the way in, and [under], if there is one, beneath it. */
        fun place(over: Screen, under: Screen?, progress: Float)

        /** [screen] is now the one the user works with: it alone takes touches. */
        fun focus(screen: Screen)
    }

    private var over: Screen? = null
    private var under: Screen? = null

    private val progress = AnimatedValue(clock, 1f, THRESHOLD) { placeAll() }

    /** Whether the back gesture holds the top screen; [dragStart] is where it caught it. */
    private var dragging = false
    private var dragStart = 1f
    private val dragVelocity = VelocityEstimator()

    /** The screen the user works with: where the running transition goes. */
    val top: Screen?
        get() = if (popping) under else over

    /**
     * Whether the running transition takes [over] away. A screen the back gesture holds stays
     * the top one until the gesture lets go, even pulled all the way out.
     */
    private val popping: Boolean
        get() = under != null && !dragging && progress.target == 0f

    /** Shows [screen] at once, removing whatever else is on the display; it is opened when [opens]. */
    fun show(screen: Screen, opens: Boolean = true) {
        dragging = false
        progress.snapTo(1f)
        listOfNotNull(over, under).forEach { if (it !== screen) host.detach(it) }
        if (over !== screen && under !== screen) attach(screen, below = false, opens)
        over = screen
        under = null
        placeAll()
        host.focus(screen)
    }

    /** Brings [screen] in over the screen on top. */
    fun push(screen: Screen) {
        if (over == null) return show(screen)
        if (popping && screen === over) {
            host.focus(screen)
            progress.animateTo(1f, Motion.MOVE, onEnd = ::settle)
            return
        }
        settle()
        under = over
        over = screen
        attach(screen, below = false)
        host.focus(screen)
        progress.snapTo(0f)
        progress.animateTo(1f, Motion.MOVE, onEnd = ::settle)
    }

    /** Takes the screen on top away, uncovering [to]. */
    fun pop(to: Screen) {
        if (under === to && !popping) {
            host.focus(to)
            progress.animateTo(0f, Motion.MOVE, releaseVelocity(), onEnd = ::settle)
            return
        }
        settle()
        if (over == null || over === to) return show(to)
        under = to
        attach(to, below = true)
        host.focus(to)
        placeAll()
        progress.animateTo(0f, Motion.MOVE, onEnd = ::settle)
    }

    /**
     * The back gesture holds the top screen [share] of the display's width further out than
     * where it caught it, uncovering [to], the screen below.
     */
    fun drag(to: Screen, share: Float) {
        if (!dragging) {
            if (under !== to || popping) {
                settle()
                if (over == null || over === to) return
                under = to
                attach(to, below = true)
            }
            progress.stop()
            dragging = true
            dragStart = progress.value
            dragVelocity.clear()
        }
        val value = (dragStart - share).coerceIn(0f, 1f)
        dragVelocity.add(clock.nowNanos(), value)
        progress.snapTo(value)
        placeAll()
    }

    /** The back gesture lets go without going back: the top screen returns to its place. */
    fun cancelDrag() {
        if (!dragging) return
        progress.animateTo(1f, Motion.MOVE, releaseVelocity(), onEnd = ::settle)
    }

    /** The finger's speed as a drag lets go, in progress per second; without one, the spring's. */
    private fun releaseVelocity(): Float {
        if (!dragging) return progress.velocity
        dragging = false
        return dragVelocity.velocity(clock.nowNanos())
    }

    /** Ends the running transition where it is going, leaving one screen at rest. */
    private fun settle() {
        val popped = popping
        dragging = false
        val leaving = under ?: return
        val staying: Screen
        if (popped) {
            staying = leaving
            over?.let(host::detach)
        } else {
            staying = over ?: return
            host.detach(leaving)
        }
        over = staying
        under = null
        val moved = progress.value != 1f
        progress.snapTo(1f)
        if (!moved) placeAll()
    }

    /** Puts [screen] on the display, opened unless it only comes back as it stood. */
    private fun attach(screen: Screen, below: Boolean, opens: Boolean = true) {
        host.attach(screen, below)
        if (opens) host.opened(screen)
    }

    private fun placeAll() {
        over?.let { host.place(it, under, progress.value) }
    }

    private companion object {
        /** Under half a pixel on any phone screen narrower than 4000 pixels. */
        const val THRESHOLD = 1f / 8000f
    }
}
