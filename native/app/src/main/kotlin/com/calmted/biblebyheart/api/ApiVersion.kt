package com.calmted.biblebyheart.api

/**
 * Which server contract versions this app may talk to. The server reports its version at
 * [ApiEndpoint.API_VERSION]; with an incompatible server the app stays fully usable offline and
 * only stops calling it.
 *
 * Mirrors the bbh-shared contract package; a test compares the two when both repositories are
 * checked out side by side.
 */
object ApiVersion {
    /** The contract version this app is built against. */
    const val CURRENT = "0.0.1"

    /**
     * App contract version to the server versions it can talk to. A table rather than equality,
     * so a server change that does not break older apps can keep them working.
     */
    private val COMPATIBLE: Map<String, Set<String>> = mapOf(
        "0.0.1" to setOf("0.0.1"),
    )

    /** Whether an app built against [appVersion] may talk to a server reporting [serverVersion]. */
    fun isCompatible(serverVersion: String, appVersion: String = CURRENT): Boolean =
        COMPATIBLE[appVersion]?.contains(serverVersion) ?: (serverVersion == appVersion)
}
