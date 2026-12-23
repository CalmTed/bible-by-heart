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
    fun aSessionKeepsTheIdNameAndEmailAndSaysNothingOfTheTokenInItsSummary() {
        val session = Session("access-1", "refresh-1", userName = "Anna", email = "a@b.c", accountId = "u-1")

        assertEquals(session, Session.from(Json.decode(Json.encode(session.toJson()))))
        assertEquals(AccountSummary("Anna", "a@b.c"), session.summary())
    }

    @Test
    fun aSessionSealedBeforeTheNameWasKeptReadsWithAnEmptyName() {
        val session = Session.from(Json.decode("""{"accessToken":"access-1","refreshToken":"refresh-1"}"""))

        assertEquals(Session("access-1", "refresh-1"), session)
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
