package com.calmted.biblebyheart.ui.nav

/**
 * The stack of screens, from [root] at the bottom to the screen the user sees on top. The root
 * screen is never popped: going back from it leaves the app, which the system does.
 *
 * [show] puts a screen on the display; it is called with the root at once, and then with the
 * new top screen after every [push] and successful [back]. [onCanGoBackChanged] hears when
 * [canGoBack] changes, so the system's own back handling can be switched off and on.
 *
 * Used on the main thread only.
 */
class Navigator(
    root: Screen,
    private val show: (Screen) -> Unit,
) {
    private val stack = mutableListOf(root)

    var onCanGoBackChanged: ((Boolean) -> Unit)? = null

    val top: Screen
        get() = stack.last()

    /** Whether [back] has a screen to go back to. */
    val canGoBack: Boolean
        get() = stack.size > 1

    init {
        show(root)
    }

    fun push(screen: Screen) {
        require(screen !in stack) { "a screen is on the stack once" }
        stack.add(screen)
        show(screen)
        if (stack.size == 2) onCanGoBackChanged?.invoke(true)
    }

    /** Pops the top screen and shows the one below; false at the root, where nothing changes. */
    fun back(): Boolean {
        if (!canGoBack) return false
        stack.removeAt(stack.lastIndex)
        show(top)
        if (stack.size == 1) onCanGoBackChanged?.invoke(false)
        return true
    }
}
