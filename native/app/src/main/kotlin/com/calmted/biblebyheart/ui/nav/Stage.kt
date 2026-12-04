package com.calmted.biblebyheart.ui.nav

import com.calmted.biblebyheart.ui.motion.AnimatedValue
import com.calmted.biblebyheart.ui.motion.FrameClock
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
 * Used on the main thread only.
 */
class Stage(clock: FrameClock, private val host: Host) {

    /** What puts the screens' views on the display. */
    interface Host {
        /** Adds [screen]'s view above the views there, or below them when [below]. */
        fun attach(screen: Screen, below: Boolean)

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

    /** The screen the user works with: where the running transition goes. */
    val top: Screen?
        get() = if (under != null && progress.target == 0f) under else over

    /** Shows [screen] at once, removing whatever else is on the display. */
    fun show(screen: Screen) {
        progress.snapTo(1f)
        listOfNotNull(over, under).forEach { if (it !== screen) host.detach(it) }
        if (over !== screen && under !== screen) host.attach(screen, below = false)
        over = screen
        under = null
        placeAll()
        host.focus(screen)
    }

    /** Brings [screen] in over the screen on top. */
    fun push(screen: Screen) {
        if (over == null) return show(screen)
        if (under != null && progress.target == 0f && screen === over) {
            host.focus(screen)
            progress.animateTo(1f, Motion.MOVE, onEnd = ::settle)
            return
        }
        settle()
        under = over
        over = screen
        host.attach(screen, below = false)
        host.focus(screen)
        progress.snapTo(0f)
        progress.animateTo(1f, Motion.MOVE, onEnd = ::settle)
    }

    /** Takes the screen on top away, uncovering [to]. */
    fun pop(to: Screen) {
        if (under === to && progress.target == 1f) {
            host.focus(to)
            progress.animateTo(0f, Motion.MOVE, onEnd = ::settle)
            return
        }
        settle()
        if (over == null || over === to) return show(to)
        under = to
        host.attach(to, below = true)
        host.focus(to)
        placeAll()
        progress.animateTo(0f, Motion.MOVE, onEnd = ::settle)
    }

    /** Ends the running transition where it is going, leaving one screen at rest. */
    private fun settle() {
        val leaving = under ?: return
        val staying: Screen
        if (progress.target == 0f) {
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

    private fun placeAll() {
        over?.let { host.place(it, under, progress.value) }
    }

    private companion object {
        /** Under half a pixel on any phone screen narrower than 4000 pixels. */
        const val THRESHOLD = 1f / 8000f
    }
}
