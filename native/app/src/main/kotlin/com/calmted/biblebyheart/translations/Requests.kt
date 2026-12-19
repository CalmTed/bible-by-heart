package com.calmted.biblebyheart.translations

/** What a fetch of one key found. */
sealed interface Fetched<out V> {
    data class Found<V>(val value: V) : Fetched<V>

    /** There is no such value, and asking again will not change that. */
    data object NotFound : Fetched<Nothing>

    /** No value for now: offline, the server refused or answered unreadably. For the log. */
    data class Unavailable(val reason: String) : Fetched<Nothing>
}

/** A wait for something fetched; [cancel] it when nothing wants it any more. */
class TextWait internal constructor(private val onCancel: () -> Unit) {
    fun cancel() = onCancel()
}

/**
 * Values that have to be fetched, asked for by screens under a key. Each key is fetched once at a
 * time however many ask for it, and a value that has arrived is remembered for as long as the
 * process lives, so asking again costs nothing.
 *
 * Keys asked for are handed to [fetch] together: those asked before [later] runs its block go in
 * one call, so a server that answers many keys at once is asked once. [fetch] works on a worker
 * and answers each key it was handed on the main thread.
 *
 * A key whose value cannot come now is fetched again on [retry] and, by itself, each time the
 * block handed to [afterPause] runs, while still waited for: a server that refused for now is not
 * asked at once, and not forgotten either. A key found to have no value is never asked for again.
 * Used on the main thread only.
 */
class Requests<K, V>(
    private val fetch: (keys: List<K>, onAnswer: (K, Fetched<V>) -> Unit) -> Unit,
    private val later: (block: () -> Unit) -> Unit = { it() },
    private val afterPause: (block: () -> Unit) -> Unit = {},
) {
    private class Wait<V>(val onValue: (V) -> Unit, val onMissing: () -> Unit)

    private val arrived = HashMap<K, V>()
    private val notFound = HashSet<K>()
    private val waiting = HashMap<K, MutableList<Wait<V>>>()
    private val fetching = HashSet<K>()

    /** Keys to fetch in the next call of [fetch]. */
    private val queued = LinkedHashSet<K>()

    /** Keys whose fetch was under way when [retry] was asked: fetched again if it ends without a value. */
    private val retryAfter = HashSet<K>()

    /** Whether a block handed to [afterPause] has not run yet. */
    private var pausing = false

    /** The value of [key] when it has arrived, else null. */
    fun value(key: K): V? = arrived[key]

    /**
     * Hands [onValue] the value of [key] once it arrives: at once when it has. Null when [key] is
     * known to have no value, so none will ever come; [onMissing] runs when that is found out while
     * waiting.
     */
    fun ask(key: K, onMissing: () -> Unit = {}, onValue: (V) -> Unit): TextWait? {
        if (key in notFound) return null
        val wait = Wait(onValue, onMissing)
        val handle = TextWait {
            val list = waiting[key] ?: return@TextWait
            list.remove(wait)
            if (list.isEmpty()) waiting.remove(key)
        }
        arrived[key]?.let { value ->
            onValue(value)
            return handle
        }
        waiting.getOrPut(key) { mutableListOf() } += wait
        start(key)
        return handle
    }

    /** Fetches again the values that could not come before and are still waited for. */
    fun retry() {
        waiting.keys.forEach { if (it in fetching) retryAfter += it }
        waiting.keys.toList().forEach(::start)
    }

    private fun start(key: K) {
        if (!fetching.add(key)) return
        queued += key
        if (queued.size == 1) later(::send)
    }

    private fun send() {
        if (queued.isEmpty()) return
        val keys = queued.toList()
        queued.clear()
        fetch(keys, ::answered)
    }

    private fun answered(key: K, answer: Fetched<V>) {
        if (!fetching.remove(key)) return
        val again = retryAfter.remove(key)
        when (answer) {
            is Fetched.Found -> {
                arrived[key] = answer.value
                waiting.remove(key)?.forEach { it.onValue(answer.value) }
            }
            Fetched.NotFound -> {
                notFound += key
                waiting.remove(key)?.forEach { it.onMissing() }
            }
            is Fetched.Unavailable -> if (key in waiting) {
                if (again) start(key) else retryAfterPause()
            }
        }
    }

    private fun retryAfterPause() {
        if (pausing) return
        pausing = true
        afterPause {
            pausing = false
            retry()
        }
    }

    companion object {
        /** How long the pause is: long enough to spare a server that refuses, and nobody waits for hours. */
        const val PAUSE_MS = 60_000L
    }
}
