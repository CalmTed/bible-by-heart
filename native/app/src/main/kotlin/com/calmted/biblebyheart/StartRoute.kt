package com.calmted.biblebyheart

import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.oldapp.OldAppMove
import java.io.File

/**
 * Where the app opens when there is no saved stack to restore: the old app's data is moved
 * first, so a person coming from it lands home with their passages; a person with no passages
 * starts at onboarding. A person whose old data could not be moved is not new either: they go
 * home, and the move is tried again on the next start.
 */
object StartRoute {
    enum class Route { ONBOARDING, HOME }

    /**
     * Moves the old app's data, then reports whether the person has passages: stored ones, or
     * old ones that could not be moved. Disk work: run it through [Storage].
     */
    fun hasPassages(parts: Storage.Parts, oldFile: File, now: Long): Boolean {
        if (OldAppMove.run(parts, oldFile, now) is OldAppMove.Outcome.Missed) return true
        return !parts.passages.isEmpty()
    }

    /**
     * The route for what [hasPassages] found. When the store cannot be read at all, the person
     * goes home rather than to onboarding: they may well have passages, and onboarding would
     * ask them to start over.
     */
    fun of(hasPassages: Result<Boolean>): Route =
        if (hasPassages.getOrDefault(true)) Route.HOME else Route.ONBOARDING
}
