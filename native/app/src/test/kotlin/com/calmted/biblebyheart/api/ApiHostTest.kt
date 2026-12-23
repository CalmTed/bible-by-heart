package com.calmted.biblebyheart.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiHostTest {
    @Test
    fun aDebugBuildTalksToStaging() {
        assertEquals(ApiHost.Server.STAGING, ApiHost.SERVER)
        assertEquals("https://staging.biblebyheart.app/", ApiHost.URL)
    }

    @Test
    fun eachGradleValueNamesItsServer() {
        assertEquals("https://staging.biblebyheart.app/", ApiHost.server("staging").url)
        assertEquals("https://biblebyheart.app/", ApiHost.server("production").url)
        assertEquals("http://localhost:3901/", ApiHost.server("local").url)
    }

    @Test(expected = IllegalStateException::class)
    fun anUnknownValueIsNoServer() {
        ApiHost.server("prod")
    }

    @Test
    fun theBuildNameSaysItsNumberTypeAndServer() {
        assertEquals("0.3.12+261221123.debug.staging", ApiHost.buildName("0.3.12", BUILD, "debug", ApiHost.Server.STAGING))
        assertEquals("0.3.12+261221123.production", ApiHost.buildName("0.3.12", BUILD, "release", ApiHost.Server.PRODUCTION))
    }

    @Test
    fun everyBuildNameIsAVersionTheApiTakes() {
        // The API takes an appVersion of at most 32 letters, digits, dots, pluses and dashes.
        val takes = Regex("^[0-9A-Za-z.+-]{1,32}$")
        // A debug build never talks to production.
        for ((type, servers) in listOf("debug" to ApiHost.Server.entries - ApiHost.Server.PRODUCTION, "release" to ApiHost.Server.entries)) {
            for (server in servers) {
                val name = ApiHost.buildName("10.10.10", BUILD, type, server)
                assertTrue(name, takes.matches(name))
            }
        }
    }

    private companion object {
        const val BUILD = 261221123L
    }
}
