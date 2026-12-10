package com.calmted.biblebyheart.account

import com.calmted.biblebyheart.api.ApiHost
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SessionStoreTest {
    private val session = Session("access", "refresh", "reader", "reader@example.com")

    @Test
    fun aSessionOpensOnTheServerThatIssuedIt() {
        for (server in ApiHost.Server.entries) {
            assertEquals(session, SessionStore.opened(SessionStore.sealedJson(session, server), server))
        }
    }

    @Test
    fun aSessionFromAnotherServerCountsAsSignedOut() {
        val production = SessionStore.sealedJson(session, ApiHost.Server.PRODUCTION)
        assertNull(SessionStore.opened(production, ApiHost.Server.STAGING))
    }

    @Test
    fun aSessionSealedWithoutAServerIsProductions() {
        assertEquals(session, SessionStore.opened(session.toJson(), ApiHost.Server.PRODUCTION))
        assertNull(SessionStore.opened(session.toJson(), ApiHost.Server.STAGING))
    }
}
