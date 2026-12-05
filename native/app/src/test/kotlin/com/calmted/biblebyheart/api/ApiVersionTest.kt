package com.calmted.biblebyheart.api

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class ApiVersionTest {
    @Test
    fun theCurrentVersionIsCompatibleWithAMatchingServer() {
        assertTrue(ApiVersion.isCompatible(ApiVersion.CURRENT))
    }

    @Test
    fun aMismatchedServerVersionIsNotCompatible() {
        assertFalse(ApiVersion.isCompatible("9.9.9"))
    }

    @Test
    fun anUnknownAppVersionFallsBackToExactMatch() {
        assertTrue(ApiVersion.isCompatible("1.2.3", appVersion = "1.2.3"))
        assertFalse(ApiVersion.isCompatible("1.2.3", appVersion = "4.5.6"))
    }

    /** The contract package beside this repository; tests run from `native/app`. */
    private val sharedSource = File("../../../bbh-shared/src")

    private fun sharedFile(name: String): String {
        val file = File(sharedSource, name)
        assumeTrue("bbh-shared is not checked out beside this repository", file.isFile)
        return file.readText()
    }

    @Test
    fun theVersionMatchesTheContractPackage() {
        val shared = Regex("""API_VERSION\s*=\s*"([^"]+)"""").find(sharedFile("apiVersion.ts"))?.groupValues?.get(1)
        assertEquals(shared, ApiVersion.CURRENT)
    }

    @Test
    fun theEndpointsMatchTheContractPackage() {
        val block = sharedFile("endpoints.ts").substringAfter("API_ENDPOINTS = {").substringBefore("}")
        val sharedPaths = Regex(""":\s*"([^"]+)"""").findAll(block).map { it.groupValues[1] }.toList()
        assertTrue(sharedPaths.isNotEmpty())
        assertEquals(sharedPaths, ApiEndpoint.entries.map { it.path })
    }
}
