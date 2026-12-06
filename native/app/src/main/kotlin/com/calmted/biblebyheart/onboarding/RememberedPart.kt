package com.calmted.biblebyheart.onboarding

/**
 * The words a passage is remembered for, as they stand in its [whole] text: shown alone on a
 * closed card, and marked inside the whole text on an opened one.
 */
class RememberedPart(val whole: String, part: String?) {
    /** Where the part starts in the whole text, or -1 when there is no part or it is not in it. */
    val start: Int = if (part.isNullOrEmpty()) -1 else whole.indexOf(part)

    /** Where the part ends in the whole text; equal to [start] when there is none. */
    val end: Int = if (start < 0 || part == null) start else start + part.length

    val isFound: Boolean get() = start >= 0

    /**
     * The part alone, with an ellipsis on each side where the passage goes on (`…so loved the
     * world…`), or the whole text when there is no part. Punctuation alone is no "going on".
     */
    val short: String = if (!isFound) {
        whole
    } else {
        fun goesOn(rest: String) = rest.any(Char::isLetterOrDigit)
        (if (goesOn(whole.substring(0, start))) ELLIPSIS else "") + whole.substring(start, end) +
            (if (goesOn(whole.substring(end))) ELLIPSIS else "")
    }

    private companion object {
        const val ELLIPSIS = "…"
    }
}
