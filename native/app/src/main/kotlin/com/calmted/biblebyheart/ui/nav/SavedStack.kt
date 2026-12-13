package com.calmted.biblebyheart.ui.nav

import android.os.Build
import android.os.Bundle
import android.os.Parcelable
import android.util.SparseArray

/**
 * The [Navigator]'s stack written into a [Bundle] the system keeps while the activity is
 * recreated or the process is ended, and the stack built again from it, each screen with what
 * it saved and the state of its views.
 *
 * The system holds this bundle in a small shared buffer, so screens save ids and positions,
 * never data they can load again.
 */
object SavedStack {
    /** Builds a screen of [kind] from what its [Screen.save] wrote into [state]. */
    fun interface Factory {
        /** Null for a kind this app does not know. */
        fun create(kind: String, state: Bundle): Screen?
    }

    private const val COUNT = "count"
    private const val KIND = "kind"
    private const val STATE = "state"
    private const val VIEWS = "views"

    fun save(screens: List<Screen>): Bundle = Bundle().apply {
        putInt(COUNT, screens.size)
        screens.forEachIndexed { i, screen ->
            putBundle(i.toString(), Bundle().apply {
                putString(KIND, screen.kind)
                putBundle(STATE, Bundle().also(screen::save))
                screen.viewState()?.let { putSparseParcelableArray(VIEWS, it) }
            })
        }
    }

    /**
     * The saved screens, bottom first; null when nothing usable is saved, so the app starts at
     * its first screen rather than on part of a stack.
     */
    fun restore(saved: Bundle, factory: Factory): List<Screen>? {
        val count = saved.getInt(COUNT)
        if (count < 1) return null
        return (0 until count).map { i ->
            val entry = saved.getBundle(i.toString()) ?: return null
            val kind = entry.getString(KIND) ?: return null
            val screen = factory.create(kind, entry.getBundle(STATE) ?: Bundle()) ?: return null
            views(entry)?.let(screen::restoreViewState)
            screen
        }
    }

    // The typed getter exists from Android 13, but is reliable only from 14.
    private fun views(entry: Bundle): SparseArray<Parcelable>? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            entry.getSparseParcelableArray(VIEWS, Parcelable::class.java)
        } else {
            @Suppress("DEPRECATION")
            entry.getSparseParcelableArray(VIEWS)
        }
}
