package com.calmted.biblebyheart.ui.art

import com.calmted.biblebyheart.ui.art.Artwork.Shape

/** The small pictures at the start of a text field, one per kind of input: an envelope, a person and a lock. */
object FieldIcons {
    const val SIZE = 24f

    fun envelope(lineColor: Int): Artwork = icon(lineColor, ENVELOPE, ENVELOPE_FLAP)

    fun person(lineColor: Int): Artwork = icon(lineColor, PERSON_HEAD, PERSON_BODY)

    fun lock(lineColor: Int): Artwork = icon(lineColor, LOCK_BODY, LOCK_SHACKLE)

    private fun icon(lineColor: Int, vararg paths: String): Artwork =
        Artwork(SIZE, SIZE, paths.map { Shape(it, stroke = lineColor, strokeWidth = LINE) })

    private const val LINE = 1.8f

    private const val ENVELOPE = "M4 6H20V18H4Z"
    private const val ENVELOPE_FLAP = "M4 6L12 13L20 6"

    private const val PERSON_HEAD = "M12 5C13.93 5 15.5 6.57 15.5 8.5C15.5 10.43 13.93 12 12 12C10.07 12 8.5 10.43 8.5 8.5C8.5 6.57 10.07 5 12 5Z"
    private const val PERSON_BODY = "M5 19.5C5.6 16.5 8.5 14.5 12 14.5C15.5 14.5 18.4 16.5 19 19.5"

    private const val LOCK_BODY = "M6 11H18V20H6Z"
    private const val LOCK_SHACKLE = "M8.5 11V8.5C8.5 6.57 10.07 5 12 5C13.93 5 15.5 6.57 15.5 8.5V11"
}
