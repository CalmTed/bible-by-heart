package com.calmted.biblebyheart.account

import com.calmted.biblebyheart.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class SessionTest {
    @Test
    fun aSessionReadsBackFromItsJson() {
        val session = Session("access-1", "refresh-1")

        assertEquals(session, Session.from(Json.decode(Json.encode(session.toJson()))))
    }

    @Test
    fun aSessionWithAMissingTokenIsRefused() {
        assertThrows(IllegalArgumentException::class.java) {
            Session.from(Json.decode("""{"accessToken":"access-1"}"""))
        }
    }

    @Test
    fun aSessionIsNotPrintedWithItsTokens() {
        val text = Session("access-1", "refresh-1").toString()

        assertFalse(text.contains("access-1"))
        assertFalse(text.contains("refresh-1"))
    }
}
