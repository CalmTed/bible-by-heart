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
    fun theBuildNameSaysTheBuildTypeAndServer() {
        assertEquals("0.3.12+debug.staging", ApiHost.buildName("0.3.12", "debug", ApiHost.Server.STAGING))
        assertEquals("0.3.12+release.production", ApiHost.buildName("0.3.12", "release", ApiHost.Server.PRODUCTION))
    }

    @Test
    fun everyBuildNameIsAVersionTheApiTakes() {
        // The API takes an appVersion of at most 32 letters, digits, dots, pluses and dashes.
        val takes = Regex("^[0-9A-Za-z.+-]{1,32}$")
        for (type in listOf("debug", "release", "benchmark")) {
            for (server in ApiHost.Server.entries) {
                val name = ApiHost.buildName("10.10.10", type, server)
                assertTrue(name, takes.matches(name))
            }
        }
    }
}
