package com.calmted.biblebyheart.ui.nav

import android.content.Context
import android.os.Bundle
import android.os.Parcelable
import android.util.SparseArray
import android.view.View

/**
 * One screen on the [Navigator]'s stack. Its view is built the first time it is shown and
 * kept while the screen stays on the stack, so scroll positions and typed text are still there
 * when the user comes back to it.
 *
 * The view paints its own opaque background: during a transition it slides over the screen
 * below, which must not show through.
 *
 * A screen can always be built again from its [kind] and what [save] wrote, because the system
 * may recreate the activity (rotation, fold, theme or language change) or end the process
 * while the app is away. The state of its views travels with it: every view that gives itself
 * an id keeps what the platform saves for it, such as a scroll position or typed text. Ids
 * need to be unique within one screen only.
 */
abstract class Screen {
    private var built: View? = null
    private var savedViews: SparseArray<Parcelable>? = null

    /** Names what this screen is, for the [SavedStack.Factory] that builds it again. */
    abstract val kind: String

    fun view(context: Context): View = built ?: createView(context).also { view ->
        built = view
        savedViews?.let(view::restoreHierarchyState)
        savedViews = null
    }

    protected abstract fun createView(context: Context): View

    /**
     * Writes what the screen needs, besides its [kind], to be built again as the user left it.
     * Nothing, the default, for a screen that is the same every time it is built.
     */
    open fun save(out: Bundle) {}

    /**
     * The saved state of the view's descendants that have ids: taken from the view when it is
     * built, else still the state it was restored with.
     */
    internal fun viewState(): SparseArray<Parcelable>? =
        built?.let { view -> SparseArray<Parcelable>().also(view::saveHierarchyState) } ?: savedViews

    /** Gives the view state saved by [viewState] to the view when it is built. */
    internal fun restoreViewState(state: SparseArray<Parcelable>) {
        val view = built
        if (view != null) view.restoreHierarchyState(state) else savedViews = state
    }

    /**
     * Whether back takes a step inside the screen rather than leaving it, such as a picker going
     * from its verses back to its chapters. While it does, the back gesture leaves the screen
     * where it is and back calls [stepBack].
     */
    open val canStepBack: Boolean
        get() = false

    /** Takes one step back inside the screen; called only while [canStepBack]. */
    open fun stepBack() {}

    /**
     * The screen comes on the display: pushed, uncovered by going back, or the first one as the app
     * starts. Its view is on the display already. It plays its opening motion here, with what it
     * shows or once that is loaded. Not called for a screen built again where it stood, nor when the
     * app itself comes back into view, so without it the view stands as it is at rest.
     */
    open fun opened() {}

    /**
     * The parts of the view that arrive one after another when the screen comes in, in the
     * order they arrive: descendants of the view, such as the cards of a column. They trail
     * behind the screen's edge and catch up as it settles, and leave in the reverse order.
     * Empty, the default, moves the view as one piece. Asked on every frame of a transition,
     * so it returns a list it already holds.
     */
    open fun parts(): List<View> = emptyList()
}
