package com.calmted.biblebyheart.ui.nav

/**
 * The stack of screens, from the root at the bottom to the screen the user sees on top. The root
 * screen is never popped: going back from it leaves the app, which the system does. A new
 * navigator starts with [screens]: the root alone, or a whole stack restored by [SavedStack].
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
) {
    constructor(root: Screen, display: Display) : this(listOf(root), display)

    /** What draws the stack; it only follows, the stack itself lives in the [Navigator]. */
    interface Display {
        /** Shows [screen] at once, with nothing else on the display. */
        fun show(screen: Screen)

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
        display.show(top)
    }

    fun push(screen: Screen) {
        require(screen !in stack) { "a screen is on the stack once" }
        stack.add(screen)
        display.push(screen)
        if (stack.size == 2) onCanGoBackChanged?.invoke(true)
    }

    /**
     * The system back gesture is under way, the finger [share] of the display's width from where
     * it started: the top screen follows it. The gesture ends in [back] or [cancelBack].
     */
    fun dragBack(share: Float) {
        if (canGoBack) display.drag(stack[stack.lastIndex - 1], share)
    }

    /** The back gesture ends without going back. */
    fun cancelBack() = display.cancelDrag()

    /** Pops the top screen and shows the one below; false at the root, where nothing changes. */
    fun back(): Boolean {
        if (!canGoBack) return false
        stack.removeAt(stack.lastIndex)
        display.pop(top)
        if (stack.size == 1) onCanGoBackChanged?.invoke(false)
        return true
    }
}
