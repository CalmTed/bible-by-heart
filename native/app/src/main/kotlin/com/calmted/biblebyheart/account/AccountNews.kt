package com.calmted.biblebyheart.account

import android.view.View

/**
 * Tells every place that shows the account that it changed: a sign-in, a sign-out, a deletion, a
 * new name. Each then reads the account again. One per process, since a call outlives the activity
 * that made it; used on the main thread only.
 */
class AccountNews {
    private val readers = mutableListOf<() -> Unit>()

    /** Runs [read] on each [tell] from now on, until the returned function is called. */
    fun follow(read: () -> Unit): () -> Unit {
        // A reader of its own, so the same function following twice is stopped once.
        val reader = { read() }
        readers += reader
        return { readers.removeAll { it === reader } }
    }

    /** As [follow], while [view] is on screen; [read] also runs each time it comes there. */
    fun follow(view: View, read: () -> Unit) {
        var stop: () -> Unit = {}
        val start = {
            stop()
            stop = follow(read)
            read()
        }
        view.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) = start()
            override fun onViewDetachedFromWindow(view: View) = stop()
        })
        if (view.isAttachedToWindow) start()
    }

    /** The account kept on this phone has changed. */
    fun tell() = readers.toList().forEach { it() }
}
