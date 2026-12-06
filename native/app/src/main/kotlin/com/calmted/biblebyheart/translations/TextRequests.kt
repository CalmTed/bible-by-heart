package com.calmted.biblebyheart.translations

import com.calmted.biblebyheart.address.Address

/**
 * Passage text that has to be fetched, asked for by screens. Each translation and address is
 * fetched once at a time however many ask for it, and text that has arrived is remembered for
 * as long as the process lives, so asking again costs nothing.
 *
 * Text that cannot come now (offline, the server unreachable) is fetched again on [retry], for
 * those still waiting for it; a passage the translation does not have is never asked for again.
 *
 * [fetch] gets the text on a worker and calls back on the main thread. Used on the main thread
 * only.
 */
class TextRequests(
    private val fetch: (translationId: String, address: Address, onAnswer: (TranslationText.Answer) -> Unit) -> Unit,
) {
    private data class Key(val translationId: String, val address: Address)

    private val arrived = HashMap<Key, String>()
    private val notFound = HashSet<Key>()
    private val waiting = HashMap<Key, MutableList<Waiting>>()
    private val fetching = HashSet<Key>()

    /** Keys whose fetch was under way when [retry] was asked: fetched again if it ends without text. */
    private val retryAfter = HashSet<Key>()

    /** A wait for text; [cancel] it when nothing wants the text any more. */
    inner class Waiting internal constructor(
        private val translationId: String,
        private val address: Address,
        internal val onText: (String) -> Unit,
        internal val onMissing: () -> Unit,
    ) {
        fun cancel() {
            val key = Key(translationId, address)
            val list = waiting[key] ?: return
            list.remove(this)
            if (list.isEmpty()) waiting.remove(key)
        }
    }

    /** The text of [address] in [translationId] when it has arrived, else null. */
    fun text(translationId: String, address: Address): String? = arrived[Key(translationId, address)]

    /**
     * Hands [onText] the text of [address] in [translationId] once it arrives: at once when it
     * has. Null when the translation is known to have no such passage, so no text will ever come;
     * [onMissing] runs when that is found out while waiting.
     */
    fun ask(translationId: String, address: Address, onMissing: () -> Unit = {}, onText: (String) -> Unit): Waiting? {
        val key = Key(translationId, address)
        if (key in notFound) return null
        val wait = Waiting(translationId, address, onText, onMissing)
        arrived[key]?.let { text ->
            onText(text)
            return wait
        }
        waiting.getOrPut(key) { mutableListOf() } += wait
        start(key)
        return wait
    }

    /** Fetches again the text that could not come before and is still waited for. */
    fun retry() {
        waiting.keys.forEach { if (it in fetching) retryAfter += it }
        waiting.keys.toList().forEach(::start)
    }

    private fun start(key: Key) {
        if (!fetching.add(key)) return
        fetch(key.translationId, key.address) { answer ->
            fetching.remove(key)
            val again = retryAfter.remove(key)
            when (answer) {
                is TranslationText.Answer.Text -> {
                    arrived[key] = answer.text
                    waiting.remove(key)?.forEach { it.onText(answer.text) }
                }
                TranslationText.Answer.NotFound -> {
                    notFound += key
                    waiting.remove(key)?.forEach { it.onMissing() }
                }
                is TranslationText.Answer.Unavailable -> if (again && key in waiting) start(key)
            }
        }
    }
}
