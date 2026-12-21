package com.calmted.biblebyheart.api

import com.calmted.biblebyheart.BuildConfig

/**
 * The bbh-api server this build talks to for passage text, accounts and reports. Debug builds
 * and the staging workflow's build use staging; only the production workflow's build uses
 * production; a debug build made with `bbh.debugServer=local` uses the developer's own. The
 * build's Gradle values pick it.
 */
object ApiHost {
    enum class Server(val label: String, val url: String) {
        STAGING("staging", "https://staging.biblebyheart.app/"),
        PRODUCTION("production", "https://biblebyheart.app/"),

        /** bbh-api on the developer's PC, reached through `adb reverse`; debug builds only. */
        LOCAL("local", "http://localhost:3901/"),
    }

    /** The server named [label]; a name that is no server stops the app rather than guess one. */
    fun server(label: String): Server =
        Server.entries.firstOrNull { it.label == label } ?: error("no bbh-api server named $label")

    /** True for an address on the local server, the one bbh-api reached by plain HTTP. */
    fun isLocal(address: String): Boolean = address.startsWith(Server.LOCAL.url)

    val SERVER: Server = server(BuildConfig.API_SERVER)

    val URL: String = SERVER.url

    /** [versionName] with the build type and server, such as "0.3.12+debug.staging". */
    fun buildName(versionName: String, buildType: String, server: Server): String =
        "$versionName+$buildType.${server.label}"
}
