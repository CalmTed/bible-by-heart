package com.calmted.biblebyheart.ui.nav

import android.content.Context
import android.view.View

/**
 * One screen on the [Navigator]'s stack. Its view is built the first time it is shown and
 * kept while the screen stays on the stack, so scroll positions and typed text are still there
 * when the user comes back to it.
 */
abstract class Screen {
    private var built: View? = null

    fun view(context: Context): View = built ?: createView(context).also { built = it }

    protected abstract fun createView(context: Context): View
}
