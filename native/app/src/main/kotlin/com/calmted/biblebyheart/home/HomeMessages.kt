package com.calmted.biblebyheart.home

import com.calmted.biblebyheart.api.ApiClient
import com.calmted.biblebyheart.api.ApiEndpoint
import com.calmted.biblebyheart.api.ApiResult
import com.calmted.biblebyheart.data.DeviceStore
import com.calmted.biblebyheart.data.asArray
import com.calmted.biblebyheart.data.asLong
import com.calmted.biblebyheart.data.asObject
import com.calmted.biblebyheart.data.asString
import com.calmted.biblebyheart.data.required
import com.calmted.biblebyheart.json.Json
import com.calmted.biblebyheart.json.JsonArray
import com.calmted.biblebyheart.json.JsonString
import com.calmted.biblebyheart.ui.AppLanguage
import java.io.IOException

/** What a message from Fedir is about; a kind this app does not know yet is news. */
enum class HomeMessageKind(val code: String) {
    NEWS("news"),
    PROBLEM("problem"),
    MAINTENANCE("maintenance");

    companion object {
        fun of(code: String): HomeMessageKind = entries.firstOrNull { it.code == code } ?: NEWS
    }
}

/** A message from Fedir for home, as bbh-api serves it: shown from [start] until [end], in ms. */
data class HomeMessage(
    val id: String,
    val kind: HomeMessageKind,
    val start: Long,
    val end: Long,
    /** "" where it was not written in that language. */
    val en: String,
    val uk: String,
)

/** The messages last served and the ids of those the person closed, as the phone keeps them. */
data class KeptMessages(val messages: List<HomeMessage>, val closed: Set<String>) {
    fun shown(now: Long, language: AppLanguage): List<ShownMessage> = HomeMessages.shown(messages, closed, now, language)

    /** When a message next begins or ends after [now]; null when none will. */
    fun nextChange(now: Long): Long? = messages.flatMap { listOf(it.start, it.end) }.filter { it > now }.minOrNull()

    companion object {
        val NONE = KeptMessages(emptyList(), emptySet())
    }
}

/** A message as home shows it. */
data class ShownMessage(val id: String, val kind: HomeMessageKind, val text: String)

/**
 * Which of Fedir's messages home shows: those begun and not ended by the phone's own clock, so
 * the last ones served still come and go offline, and never one the person closed, whatever was
 * edited in it since. Each is in the interface's language, or in the other where only that one
 * was written.
 */
object HomeMessages {
    fun shown(messages: List<HomeMessage>, closed: Set<String>, now: Long, language: AppLanguage): List<ShownMessage> =
        messages
            .filter { it.start <= now && now < it.end && it.id !in closed }
            .sortedWith(compareBy({ it.start }, { it.id }))
            .mapNotNull { message ->
                textIn(message, language).takeIf { it.isNotBlank() }?.let { ShownMessage(message.id, message.kind, it) }
            }

    private fun textIn(message: HomeMessage, language: AppLanguage): String {
        val (own, other) = when (language) {
            AppLanguage.ENGLISH -> message.en to message.uk
            AppLanguage.UKRAINIAN -> message.uk to message.en
        }
        return own.ifBlank { other }.trim()
    }

    /** The ids closed that are still among [served]: one no longer served will never come back. */
    fun stillClosed(closed: Set<String>, served: List<HomeMessage>): Set<String> =
        closed.intersect(served.map { it.id }.toSet())

    /** The messages in bbh-api's answer, or in the copy of it the phone keeps. */
    fun read(text: String): List<HomeMessage> =
        Json.decode(text).asObject().required("messages").asArray().map { it.asObject() }.map { row ->
            HomeMessage(
                id = row.required("id").asString(),
                kind = HomeMessageKind.of(row.required("kind").asString()),
                start = row.required("start").asLong(),
                end = row.required("end").asLong(),
                en = row["en"]?.asString().orEmpty(),
                uk = row["uk"]?.asString().orEmpty(),
            )
        }

    /** What the phone keeps. Disk work: run it on a worker, through the storage. */
    fun kept(device: DeviceStore): KeptMessages = KeptMessages(
        device.homeMessages()?.let(::read).orEmpty(),
        device.closedMessages()?.let(::readIds).orEmpty(),
    )

    /** Keeps the answer [served] in place of the last one, forgetting the closed ids it no longer holds. */
    fun keepServed(device: DeviceStore, served: String): KeptMessages {
        val messages = read(served)
        val closed = stillClosed(device.closedMessages()?.let(::readIds).orEmpty(), messages)
        device.setHomeMessages(served)
        device.setClosedMessages(writeIds(closed))
        return KeptMessages(messages, closed)
    }

    /** Closes the message [id] on this phone for good. */
    fun close(device: DeviceStore, id: String) {
        val closed = device.closedMessages()?.let(::readIds).orEmpty()
        device.setClosedMessages(writeIds(closed + id))
    }

    /** The answer of bbh-api, as it came. The call blocks: run it on the task executor. */
    fun fetch(api: ApiClient): String =
        when (val result = api.call(ApiClient.Method.GET, ApiEndpoint.HOME_MESSAGES)) {
            is ApiResult.Ok -> result.body
            is ApiResult.Refused -> throw IOException("refused ${result.status}: ${result.message}")
            is ApiResult.NoAnswer -> throw IOException(result.reason)
            is ApiResult.Incompatible -> throw IOException("incompatible server ${result.serverVersion}")
        }

    fun writeIds(ids: Set<String>): String = Json.encode(JsonArray(ids.sorted().map(::JsonString)))

    fun readIds(text: String): Set<String> = Json.decode(text).asArray().map { it.asString() }.toSet()
}
