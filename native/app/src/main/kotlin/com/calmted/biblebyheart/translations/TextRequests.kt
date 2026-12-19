package com.calmted.biblebyheart.translations

import com.calmted.biblebyheart.address.Address

/**
 * Passage text that has to be fetched address by address, asked for by screens, through
 * [Requests]: each translation and address is fetched once at a time, arrived text is remembered
 * for the process, text that cannot come now is fetched again on [retry] and after a pause.
 *
 * [fetch] gets the text on a worker and calls back on the main thread. Used on the main thread
 * only.
 */
class TextRequests(
    afterPause: (block: () -> Unit) -> Unit = {},
    fetch: (translationId: String, address: Address, onAnswer: (TranslationText.Answer) -> Unit) -> Unit,
) {
    private data class Key(val translationId: String, val address: Address)

    private val requests = Requests<Key, String>({ keys, onAnswer ->
        keys.forEach { key -> fetch(key.translationId, key.address) { onAnswer(key, fetched(it)) } }
    }, afterPause = afterPause)

    /** The text of [address] in [translationId] when it has arrived, else null. */
    fun text(translationId: String, address: Address): String? = requests.value(Key(translationId, address))

    /**
     * Hands [onText] the text of [address] in [translationId] once it arrives: at once when it
     * has. Null when the translation is known to have no such passage, so no text will ever come;
     * [onMissing] runs when that is found out while waiting.
     */
    fun ask(translationId: String, address: Address, onMissing: () -> Unit = {}, onText: (String) -> Unit): TextWait? =
        requests.ask(Key(translationId, address), onMissing, onText)

    /** Fetches again the text that could not come before and is still waited for. */
    fun retry() = requests.retry()

    private fun fetched(answer: TranslationText.Answer): Fetched<String> = when (answer) {
        is TranslationText.Answer.Text -> Fetched.Found(answer.text)
        TranslationText.Answer.NotFound -> Fetched.NotFound
        is TranslationText.Answer.Unavailable -> Fetched.Unavailable(answer.reason)
    }
}
