package com.calmted.biblebyheart.ui.nav

/**
 * The stack of screens, from [root] at the bottom to the screen the user sees on top. The root
 * screen is never popped: going back from it leaves the app, which the system does.
 *
 * [display] puts the screens on the display: it shows the root at once, then hears every
 * [push] and every successful [back]. [onCanGoBackChanged] hears when [canGoBack] changes, so
 * the system's own back handling can be switched off and on.
 *
 * Used on the main thread only.
 */
class Navigator(
    root: Screen,
    private val display: Display,
) {
    /** What draws the stack; it only follows, the stack itself lives in the [Navigator]. */
    interface Display {
        /** Shows [screen] at once, with nothing else on the display. */
        fun show(screen: Screen)

        /** Brings [screen] in over the screen on top. */
        fun push(screen: Screen)

        /** Takes the top screen away, back to [to], the screen that was below it. */
        fun pop(to: Screen)
    }

    private val stack = mutableListOf(root)

    var onCanGoBackChanged: ((Boolean) -> Unit)? = null

    val top: Screen
        get() = stack.last()

    /** Whether [back] has a screen to go back to. */
    val canGoBack: Boolean
        get() = stack.size > 1

    init {
        display.show(root)
    }

    fun push(screen: Screen) {
        require(screen !in stack) { "a screen is on the stack once" }
        stack.add(screen)
        display.push(screen)
        if (stack.size == 2) onCanGoBackChanged?.invoke(true)
    }

    /** Pops the top screen and shows the one below; false at the root, where nothing changes. */
    fun back(): Boolean {
        if (!canGoBack) return false
        stack.removeAt(stack.lastIndex)
        display.pop(top)
        if (stack.size == 1) onCanGoBackChanged?.invoke(false)
        return true
    }
}
