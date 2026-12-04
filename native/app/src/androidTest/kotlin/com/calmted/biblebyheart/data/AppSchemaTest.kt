package com.calmted.biblebyheart.data

import com.calmted.biblebyheart.data.MigrationHarness.newFile
import org.junit.Assert.assertEquals
import org.junit.Test

/** The app's real migrations run on the phone's own sqlite. */
class AppSchemaTest {
    @Test
    fun buildsFromNothing() {
        val schema = AppSchema.schema
        Database.open(newFile("app-fresh"), schema).use { db -> assertEquals(schema.version, db.version) }
    }
}
