package com.calmted.biblebyheart.data

/**
 * The app's own database. Every change to its tables is a [Migration] appended here, with a
 * device test that a database at the previous version keeps its records through it.
 */
object AppSchema {
    val schema = Schema(emptyList())
}
