package com.calmted.biblebyheart.api

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL

/** What [FakeServer] answers one path with: a status and a body, or a failure to connect. */
class Answer(val status: Int, val body: String = "", val failure: IOException? = null)

/**
 * Stands in for the network in tests: answers by path (the query is ignored) and keeps every
 * connection it opened. Hand [open] to an [ApiClient].
 */
class FakeServer {
    val answers = mutableMapOf<String, Answer>()
    val opened = mutableListOf<FakeConnection>()

    fun open(url: URL): HttpURLConnection {
        val answer = answers[url.path.removePrefix("/")] ?: Answer(404, "Not found")
        return FakeConnection(url, answer).also { opened += it }
    }

    fun calls(endpoint: ApiEndpoint) = opened.count { it.url.path == "/" + endpoint.path }

    /** Answers the version check with [version]. */
    fun speaks(version: String = ApiVersion.CURRENT) {
        answers[ApiEndpoint.API_VERSION.path] = Answer(200, """{"version":"$version"}""")
    }
}

class FakeConnection(url: URL, private val answer: Answer) : HttpURLConnection(url) {
    val sent = ByteArrayOutputStream()
    var disconnected = false

    /** The headers and the method the client set, as the server would receive them. */
    val headers = mutableMapOf<String, String>()
    var methodSent = ""
        private set

    override fun setRequestProperty(key: String, value: String) {
        headers[key] = value
        super.setRequestProperty(key, value)
    }

    override fun setRequestMethod(method: String) {
        methodSent = method
        super.setRequestMethod(method)
    }

    override fun connect() = Unit
    override fun usingProxy() = false
    override fun disconnect() {
        disconnected = true
    }

    override fun getResponseCode(): Int {
        answer.failure?.let { throw it }
        return answer.status
    }

    override fun getInputStream(): InputStream =
        if (answer.status in 200..299) answer.body.byteInputStream() else throw IOException("status ${answer.status}")

    override fun getErrorStream(): InputStream? =
        if (answer.status in 200..299) null else answer.body.byteInputStream()

    override fun getOutputStream(): OutputStream = sent
}
