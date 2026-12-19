package com.calmted.biblebyheart.ui.nav

/**
 * The stack of screens, from the root at the bottom to the screen the user sees on top. The root
 * screen is never popped: going back from it leaves the app, which the system does. A new
 * navigator starts with [screens]: the root alone, or a whole stack restored by [SavedStack], whose
 * top does not open anew: [opens] is false for it.
 *
 * [display] puts the screens on the display: it shows the top one at once, then hears every
 * [push] and every successful [back]. [onCanGoBackChanged] hears when [canGoBack] changes, so
 * the system's own back handling can be switched off and on.
 *
 * Used on the main thread only.
 */
class Navigator(
    screens: List<Screen>,
    private val display: Display,
    opens: Boolean = true,
) {
    constructor(root: Screen, display: Display) : this(listOf(root), display)

    /** What draws the stack; it only follows, the stack itself lives in the [Navigator]. */
    interface Display {
        /** Shows [screen] at once, with nothing else on the display; it is opened when [opens]. */
        fun show(screen: Screen, opens: Boolean)

        /** Brings [screen] in over the screen on top. */
        fun push(screen: Screen)

        /** Takes the top screen away, back to [to], the screen that was below it. */
        fun pop(to: Screen)

        /**
         * The back gesture holds the top screen [share] of the display's width away from its
         * place, uncovering [to], the screen below it. A [pop] to [to] or [cancelDrag] lets go.
         */
        fun drag(to: Screen, share: Float)

        /** The back gesture lets go without going back. */
        fun cancelDrag()
    }

    private val stack = screens.toMutableList()

    var onCanGoBackChanged: ((Boolean) -> Unit)? = null

    /** The whole stack, bottom first, as [SavedStack] saves it. */
    val screens: List<Screen>
        get() = stack.toList()

    val top: Screen
        get() = stack.last()

    /** Whether [back] has a screen to go back to. */
    val canGoBack: Boolean
        get() = stack.size > 1

    init {
        require(stack.isNotEmpty()) { "a stack has its root screen" }
        require(stack.distinct().size == stack.size) { "a screen is on the stack once" }
        display.show(top, opens)
    }

    fun push(screen: Screen) {
        require(screen !in stack) { "a screen is on the stack once" }
        stack.add(screen)
        display.push(screen)
        if (stack.size == 2) onCanGoBackChanged?.invoke(true)
    }

    /**
     * Makes [screens] the whole stack, bottom first: its top comes in over the screen on top
     * the way a pushed screen does, and back then leads through the rest of [screens]. For a
     * step that is not meant to be undone, such as a finished session handing over to its
     * summary. The new top is a screen not on the stack yet.
     */
    fun replace(screens: List<Screen>) {
        require(screens.isNotEmpty()) { "a stack has its root screen" }
        require(screens.distinct().size == screens.size) { "a screen is on the stack once" }
        require(screens.last() !in stack) { "the new top is a screen not on the stack yet" }
        val could = canGoBack
        stack.clear()
        stack.addAll(screens)
        display.push(top)
        if (canGoBack != could) onCanGoBackChanged?.invoke(canGoBack)
    }

    /**
     * The system back gesture is under way, the finger [share] of the display's width from where
     * it started: the top screen follows it. The gesture ends in [back] or [cancelBack].
     */
    fun dragBack(share: Float) {
        if (canGoBack && !top.canStepBack) display.drag(stack[stack.lastIndex - 1], share)
    }

    /** The back gesture ends without going back. */
    fun cancelBack() = display.cancelDrag()

    /**
     * Takes the top screen one step back when it [Screen.canStepBack], else pops it and shows the
     * one below; false at the root, where nothing changes.
     */
    fun back(): Boolean {
        if (!canGoBack) return false
        if (top.canStepBack) {
            top.stepBack()
            return true
        }
        return pop()
    }

    /**
     * Pops the top screen, whatever steps it could still take back, and shows the one below, such
     * as a picker closing once its choice is made; false at the root, where nothing changes.
     */
    fun pop(): Boolean {
        if (!canGoBack) return false
        stack.removeAt(stack.lastIndex)
        display.pop(top)
        if (stack.size == 1) onCanGoBackChanged?.invoke(false)
        return true
    }
}
