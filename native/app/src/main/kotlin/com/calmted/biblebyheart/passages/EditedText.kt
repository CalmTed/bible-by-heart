package com.calmted.biblebyheart.passages

import com.calmted.biblebyheart.text.Typeable

/**
 * The text of a passage in the editor: the translation's text once it has come ([fetched]),
 * and the text changed by hand ([own]), which the passage keeps in place of it. [editing] is
 * whether the text is open as a field.
 */
data class EditedText(
    val fetched: String? = null,
    /** The text as changed by hand; null while the passage keeps the translation's text. */
    val own: String? = null,
    val editing: Boolean = false,
) {
    /** The passage's text; null while the translation's is on its way and nothing was typed. */
    val text: String?
        get() = own ?: fetched

    /** The text can be added: it is there and holds more than spaces. */
    val ready: Boolean
        get() = !text.isNullOrBlank()

    /** The text differs from the translation's, so putting it back loses a hand change and asks first. */
    val canPutBack: Boolean
        get() = fetched != null && own != null

    /** Something was typed by hand that another address or translation would drop, so it asks first. */
    val typedByHand: Boolean
        get() = !own.isNullOrBlank()

    /**
     * The translation's text came, with its characters that have a typeable twin turned into it, as
     * the field turns them; a hand change stays, unless it is the same text.
     */
    fun arrived(text: String): EditedText {
        val folded = Typeable.fold(text)
        return copy(fetched = folded, own = own?.takeIf { it != folded })
    }

    fun open(): EditedText = copy(editing = true)

    /** The field now holds [field]: the same as the translation's text is no hand change. */
    fun typed(field: String): EditedText = copy(own = field.takeIf { it != fetched })

    fun done(): EditedText = copy(editing = false)

    fun putBack(): EditedText = copy(own = null)
}
