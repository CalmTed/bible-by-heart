package com.calmted.biblebyheart.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class IdListTest {
    @Test
    fun idsJoinWithCommasAndAnIdHoldingOneIsRefused() {
        assertEquals("", IdList.join(emptyList()))
        assertEquals(emptyList<String>(), IdList.split(""))
        assertEquals("t1,t2", IdList.join(listOf("t1", "t2")))
        assertEquals(listOf("t1", "t2"), IdList.split("t1,t2"))
        assertThrows(IllegalArgumentException::class.java) { IdList.join(listOf("a,b")) }
        assertThrows(IllegalArgumentException::class.java) { IdList.join(listOf("")) }
    }
}
