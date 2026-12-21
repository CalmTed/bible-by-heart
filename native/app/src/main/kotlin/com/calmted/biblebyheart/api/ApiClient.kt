package com.calmted.biblebyheart.api

import com.calmted.biblebyheart.BuildConfig
import com.calmted.biblebyheart.json.Json
import com.calmted.biblebyheart.json.JsonException
import com.calmted.biblebyheart.json.JsonObject
import com.calmted.biblebyheart.json.JsonString
import com.calmted.biblebyheart.json.JsonValue
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import javax.net.ssl.HttpsURLConnection

/**
 * Calls bbh-api over HTTPS (plain HTTP only to the developer's own, [ApiHost.Server.LOCAL]). Every call blocks, so it runs on the task executor, never on the
 * main thread; calls from several workers at once are safe.
 *
 * Before a call it makes sure the server speaks a contract this app knows ([ApiVersion]). The
 * server's version is remembered for [VERSION_CHECK_INTERVAL_MS], so a burst of calls asks once,
 * and a server updated meanwhile is noticed soon after. An incompatible server is not called.
 *
 * [host] is the API's root, `https://` or the local server's, and ending in `/`. [open] and [nowMillis] are replaced
 * only by tests; [nowMillis] has to be a clock that never goes back.
 */
class ApiClient(
    private val host: String,
    private val open: (URL) -> HttpURLConnection = ::openHttps,
    private val nowMillis: () -> Long = { System.nanoTime() / 1_000_000 },
) {
    init {
        require((host.startsWith("https://") || ApiHost.isLocal(host)) && host.endsWith("/")) { "not an https root: $host" }
    }

    enum class Method { GET, POST, DELETE }

    private val versionLock = Any()
    private var knownServerVersion: String? = null
    private var knownAtMillis = 0L

    /** Calls [endpoint] with [query] added to its path, sending [body] as JSON when given. */
    fun call(
        method: Method,
        endpoint: ApiEndpoint,
        body: JsonValue? = null,
        query: List<Pair<String, String>> = emptyList(),
        accessToken: String? = null,
    ): ApiResult = checkVersion() ?: exchange(method, endpoint.path + queryString(query), body, accessToken)

    private fun queryString(query: List<Pair<String, String>>): String =
        if (query.isEmpty()) {
            ""
        } else {
            query.joinToString("&", prefix = "?") { (key, value) -> "${encode(key)}=${encode(value)}" }
        }

    private fun encode(text: String): String = URLEncoder.encode(text, Charsets.UTF_8.name())

    /**
     * Null when the server is compatible; otherwise why the call cannot go ahead. The check holds
     * the lock while it asks, so calls made meanwhile wait for its answer instead of asking too.
     */
    private fun checkVersion(): ApiResult? = synchronized(versionLock) {
        val known = knownServerVersion
        val age = nowMillis() - knownAtMillis
        val version = if (known != null && age in 0 until VERSION_CHECK_INTERVAL_MS) {
            known
        } else {
            val answer = exchange(Method.GET, ApiEndpoint.API_VERSION.path, null)
            if (answer !is ApiResult.Ok) return answer
            val read = readVersion(answer.body)
                ?: return ApiResult.NoAnswer("the version answer is not the API's")
            knownServerVersion = read
            knownAtMillis = nowMillis()
            read
        }
        if (ApiVersion.isCompatible(version)) null else ApiResult.Incompatible(version)
    }

    private fun readVersion(body: String): String? = try {
        ((Json.decode(body) as? JsonObject)?.get("version") as? JsonString)?.value
    } catch (e: JsonException) {
        null
    }

    private fun exchange(method: Method, path: String, body: JsonValue?, accessToken: String? = null): ApiResult {
        val connection = try {
            open(URL(host + path))
        } catch (e: IOException) {
            return ApiResult.NoAnswer(e.toString())
        }
        return try {
            connection.requestMethod = method.name
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.useCaches = false
            // A redirect could lead away from the API's host; the API never sends one.
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("User-Agent", USER_AGENT)
            if (accessToken != null) connection.setRequestProperty("Authorization", "Bearer $accessToken")
            if (body != null) {
                val bytes = Json.encode(body).toByteArray(Charsets.UTF_8)
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.setFixedLengthStreamingMode(bytes.size)
                connection.outputStream.use { it.write(bytes) }
            }
            val status = connection.responseCode
            when (status) {
                in 200..299 -> ApiResult.Ok(readText(connection.inputStream))
                in 100..599 -> ApiResult.Refused(
                    status,
                    connection.errorStream?.let(::readText).orEmpty().take(MAX_MESSAGE_CHARS),
                )
                else -> ApiResult.NoAnswer("not an HTTP answer")
            }
        } catch (e: IOException) {
            ApiResult.NoAnswer(e.toString())
        } finally {
            connection.disconnect()
        }
    }

    /** The whole body as UTF-8; a body larger than any answer of the API is refused. */
    private fun readText(stream: InputStream): String = stream.use { input ->
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(BUFFER_BYTES)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            out.write(buffer, 0, count)
            if (out.size() > MAX_BODY_BYTES) throw IOException("answer larger than $MAX_BODY_BYTES bytes")
        }
        out.toString(Charsets.UTF_8.name())
    }

    companion object {
        const val VERSION_CHECK_INTERVAL_MS = 60_000L

        /** How the app names itself, so the server counts requests by app and version; nothing about the person. */
        val USER_AGENT = "BibleByHeart/${BuildConfig.VERSION_NAME} (Android)"
        private const val CONNECT_TIMEOUT_MS = 10_000
        private const val READ_TIMEOUT_MS = 20_000
        private const val BUFFER_BYTES = 8 * 1024

        /** The server's refusals are one short sentence; a proxy's error page is cut to this. */
        private const val MAX_MESSAGE_CHARS = 500

        /** Far above the largest answer (a long passage's text); stops a runaway body early. */
        private const val MAX_BODY_BYTES = 4 * 1024 * 1024

        private fun openHttps(url: URL): HttpURLConnection =
            url.openConnection().let { opened ->
                if (opened is HttpsURLConnection) opened
                else if (opened is HttpURLConnection && ApiHost.isLocal(url.toString())) opened
                else throw IOException("not an https connection: $url")
            }
    }
}
