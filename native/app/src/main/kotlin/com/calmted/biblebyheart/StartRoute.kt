package com.calmted.biblebyheart

import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.oldapp.OldAppMove
import java.io.File

/**
 * Where the app opens when there is no saved stack to restore: the old app's data is moved
 * first, so a person coming from it lands home with their passages; a person with no passages
 * starts at onboarding. A person whose old data could not be moved is told so calmly, and the
 * move is tried again on the next start.
 */
object StartRoute {
    sealed interface Route {
        data object Onboarding : Route
        data object Home : Route

        /** The old app's data is there but was not moved; [reason] says why, for a report. */
        data class MoveMissed(val reason: String) : Route
    }

    /**
     * Moves the old app's data, then finds where to open. Disk work: run it through [Storage].
     */
    fun find(parts: Storage.Parts, oldFile: File, now: Long): Route {
        val move = OldAppMove.run(parts, oldFile, now)
        if (move is OldAppMove.Outcome.Missed) return Route.MoveMissed(move.reason.take(MAX_REASON))
        return if (parts.passages.isEmpty()) Route.Onboarding else Route.Home
    }

    /**
     * The route [find] found. When the store cannot be read at all, the person goes home rather
     * than to onboarding: they may well have passages, and onboarding would ask them to start over.
     */
    fun of(found: Result<Route>): Route = found.getOrDefault(Route.Home)

    /** A reason for a report, from what made finding the route fail. */
    fun reasonOf(e: Throwable): String =
        listOfNotNull(e.javaClass.simpleName, e.message).joinToString(": ").take(MAX_REASON)

    /** The longest reason kept: it travels in the saved stack and in a report the person reads. */
    const val MAX_REASON = 1000
}
