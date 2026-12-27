package com.calmted.biblebyheart.ui.motion

import org.junit.Assert.assertEquals
import org.junit.Test

class RowOrderTest {
    private fun leaving(before: String, now: String) =
        RowOrder.leaving(before.map(Char::toString), now.map(Char::toString)).joinToString("")

    @Test
    fun `a row that left stays behind the one it stood behind`() {
        assertEquals("abcd", leaving("abcd", "abd"))
        assertEquals("abcd", leaving("abcd", "bcd"))
        assertEquals("abcd", leaving("abcd", "abc"))
    }

    @Test
    fun `rows that left together keep their order`() {
        assertEquals("abcd", leaving("abcd", "ad"))
        assertEquals("abcd", leaving("abcd", "d"))
        assertEquals("abc", leaving("abc", ""))
    }

    @Test
    fun `a new row stands in its own place`() {
        assertEquals("abxc", leaving("abc", "axc"))
        assertEquals("abcx", leaving("abc", "abcx"))
        assertEquals("abc", leaving("", "abc"))
    }

    @Test
    fun `a row that left follows its neighbour to the neighbour's new place`() {
        assertEquals("cab", leaving("abc", "ca"))
    }
}
