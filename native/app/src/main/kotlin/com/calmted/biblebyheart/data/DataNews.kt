package com.calmted.biblebyheart.data

/**
 * Tells every screen that shows stored data that it changed from outside the screen, as when a sync
 * wrote what another phone changed. Each open screen then reads its data again, through
 * [follow], which also reads it each time the screen comes back into view. A training going on
 * does not follow it, so it is never disturbed. One per process.
 */
object DataNews : News()
