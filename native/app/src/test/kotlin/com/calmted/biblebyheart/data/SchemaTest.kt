package com.calmted.biblebyheart.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class SchemaTest {
    private val first = Migration("CREATE TABLE a (id TEXT PRIMARY KEY)")
    private val second = Migration("CREATE TABLE b (id TEXT PRIMARY KEY)")
    private val third = Migration("ALTER TABLE a ADD COLUMN note TEXT", "CREATE INDEX a_note ON a (note)")
    private val schema = Schema(listOf(first, second, third))

    @Test
    fun versionIsTheNumberOfMigrations() {
        assertEquals(3, schema.version)
        assertEquals(0, Schema(emptyList()).version)
    }

    @Test
    fun freshDatabaseRunsEveryMigrationNumberedFromOne() {
        val pending = schema.pendingFrom(0)
        assertEquals(listOf(1, 2, 3), pending.map { it.first })
        assertSame(first, pending[0].second)
        assertSame(third, pending[2].second)
    }

    @Test
    fun olderDatabaseRunsOnlyTheMigrationsAfterItsVersion() {
        val pending = schema.pendingFrom(1)
        assertEquals(listOf(2, 3), pending.map { it.first })
        assertSame(second, pending[0].second)
    }

    @Test
    fun currentDatabaseRunsNothing() {
        assertTrue(schema.pendingFrom(3).isEmpty())
    }

    @Test
    fun newerDatabaseIsRefused() {
        val error = runCatching { schema.pendingFrom(4) }.exceptionOrNull()
        assertTrue(error is NewerDatabaseException)
        assertEquals(4, (error as NewerDatabaseException).found)
        assertEquals(3, error.known)
    }

    @Test
    fun upToKeepsTheFirstMigrations() {
        val older = schema.upTo(2)
        assertEquals(2, older.version)
        assertSame(second, older.migrations[1])
        assertEquals(0, schema.upTo(0).version)
    }

    @Test
    fun migrationKeepsItsStatementsInOrder() {
        assertEquals(
            listOf("ALTER TABLE a ADD COLUMN note TEXT", "CREATE INDEX a_note ON a (note)"),
            third.statements,
        )
    }
}
