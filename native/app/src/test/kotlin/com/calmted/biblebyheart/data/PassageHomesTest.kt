package com.calmted.biblebyheart.data

import org.junit.Assert.assertEquals
import org.junit.Test

class PassageHomesTest {
    private val homes = PassageHomes(mapOf("a" to "b", "b" to "c", "x" to "y", "loop1" to "loop2", "loop2" to "loop1"))

    @Test
    fun aJoinedPassagesTestsCountWhereItsJoinsEnd() {
        assertEquals("c", homes.of("a"))
        assertEquals("c", homes.of("c"))
        assertEquals("y", homes.of("x"))
        assertEquals("alone", homes.of("alone"))
    }

    @Test
    fun aLoopOfJoinsEndsWhereItWouldComeBack() {
        assertEquals("loop2", homes.of("loop1"))
    }

    @Test
    fun thePassagesWhoseTestsCountInOneAreItsMembers() {
        assertEquals(listOf("c", "alone", "a", "b"), homes.members(listOf("c", "alone")))
        assertEquals(mapOf("c" to listOf("c", "a", "b"), "y" to listOf("y", "x")), homes.groups().filterKeys { !it.startsWith("loop") })
    }
}
