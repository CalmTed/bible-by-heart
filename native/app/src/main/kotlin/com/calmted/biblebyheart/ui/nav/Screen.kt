package com.calmted.biblebyheart.ui.nav

import android.content.Context
import android.view.View

/**
 * One screen on the [Navigator]'s stack. Its view is built the first time it is shown and
 * kept while the screen stays on the stack, so scroll positions and typed text are still there
 * when the user comes back to it.
 *
 * The view paints its own opaque background: during a transition it slides over the screen
 * below, which must not show through.
 */
abstract class Screen {
    private var built: View? = null

    fun view(context: Context): View = built ?: createView(context).also { built = it }

    protected abstract fun createView(context: Context): View

    /**
     * The parts of the view that arrive one after another when the screen comes in, in the
     * order they arrive: descendants of the view, such as the cards of a column. They trail
     * behind the screen's edge and catch up as it settles, and leave in the reverse order.
     * Empty, the default, moves the view as one piece. Asked on every frame of a transition,
     * so it returns a list it already holds.
     */
    open fun parts(): List<View> = emptyList()
}
