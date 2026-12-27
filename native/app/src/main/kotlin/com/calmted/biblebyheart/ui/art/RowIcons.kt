package com.calmted.biblebyheart.ui.art

import com.calmted.biblebyheart.ui.art.Artwork.Shape

/** The line icons at the start of the settings rows, on a 24-unit canvas, outlined in one color. */
object RowIcons {
    const val SIZE = 24f

    fun of(d: String, lineColor: Int): Artwork = Artwork(SIZE, SIZE, listOf(Shape(d, stroke = lineColor, strokeWidth = LINE)))

    /** An upward arrow in a circle. */
    val LEVEL = circle(12f, 12f, 9f) + "M12 16.5V8M8.5 11.5L12 8L15.5 11.5"

    /** A flame: the run of days going on. */
    const val FLAME = "M12 21C8 21 5.5 18.3 5.5 15C5.5 11 9 9.5 9.5 5C12 6.5 13.5 9 13 11.5C14.2 10.8 15 9.6 15.2 8.2C17.3 10 18.5 12.4 18.5 15C18.5 18.3 16 21 12 21Z"

    /** A crown: the passages learned by heart. */
    const val CROWN = "M3 8L7 12L12 5L17 12L21 8L19 18H5Z M5 21H19"

    /** A phone between two pairs of buzz lines. */
    const val VIBRATION = "M9 4H15V20H9ZM5 9V15M19 9V15M2 10.5V13.5M22 10.5V13.5"

    /** Four bars of a chart. */
    const val BARS = "M5 20V13M10 20V6M15 20V10M20 20V15"

    /** An open book with its spine. */
    const val BOOK = "M4 5C6 4 9 4 12 6C15 4 18 4 20 5V19C18 18 15 18 12 20C9 18 6 18 4 19ZM12 6V20"

    /** A price tag with its hole. */
    const val TAG = "M3 4V11L13 21L21 13L11 3H4ZM7.5 7.5H7.6"

    /** A globe with its equator and one meridian. */
    val GLOBE = circle(12f, 12f, 9f) + "M3 12H21M12 3C15 6 15 18 12 21M12 3C9 6 9 18 12 21"

    /** A crescent moon. */
    const val MOON = "M20 14.5C18.9 18.3 15.4 21 11.3 21C6.2 21 2 16.8 2 11.7C2 7.6 4.7 4.1 8.5 3C7.6 9.6 13.9 15.9 20 14.5Z"

    /** An "i" in a circle. */
    val INFO = circle(12f, 12f, 9f) + "M12 11V16.5M12 7.5V7.6"

    /** A shield with a tick. */
    const val SHIELD = "M12 3L20 6V12C20 16.5 16.5 20 12 21C7.5 20 4 16.5 4 12V6ZM8.5 12L11 14.5L15.5 10"

    /** A page with a folded corner and two lines. */
    const val DOC = "M6 3H14L19 8V21H6ZM14 3V8H19M9 13H16M9 17H16"

    /** A clock face at a few minutes past noon. */
    val CLOCK = circle(12f, 12f, 9f) + "M12 7V12L15.5 14"

    /** A bell with its clapper. */
    const val BELL = "M6 16V11C6 7.7 8.7 5 12 5C15.3 5 18 7.7 18 11V16L20 18H4ZM10 21H14"

    /** An hourglass. */
    const val HOURGLASS = "M6 3H18M6 21H18M7 3C7 8 12 10 12 12C12 14 7 16 7 21M17 3C17 8 12 10 12 12C12 14 17 16 17 21"

    /** A calendar page with its two rings. */
    const val SESSIONS = "M4 5H20V19H4ZM4 9H20M8 3V7M16 3V7"

    /** Two letters A, a small and a large one: the size of the scripture text. */
    const val TEXT_SIZE = "M2 19L7 6L12 19M4.2 14.5H9.8M15.5 19L19 10L22.5 19M16.6 16H21.4"

    /** Two angle brackets with a slash between them: code, for developer rows. */
    const val CODE = "M8 7L3 12L8 17M16 7L21 12L16 17M14 4L10 20"

    /** An arrow down into a tray: a copy saved to the phone. */
    const val DOWNLOAD = "M12 4V15M7.5 10.5L12 15L16.5 10.5M5 19.5H19"

    /** An arrow up out of a tray: a copy taken back onto the phone. */
    const val UPLOAD = "M12 20V9M7.5 13.5L12 9L16.5 13.5M5 4.5H19"

    /** Two arrows going round: sync. */
    const val SYNC = "M19.5 9.5C18.4 6.3 15.4 4 12 4C8.6 4 5.8 6.1 4.6 9M4.5 14.5C5.6 17.7 8.6 20 12 20C15.4 20 18.2 17.9 19.4 15M20 4.5V9.5H15M4 19.5V14.5H9"

    /** A bin with its lid. */
    const val TRASH = "M5 7H19M9 7V4.5H15V7M7 7L8 20H16L17 7M10 11V16M14 11V16"

    private const val LINE = 1.9f

    /** A circle around ([cx], [cy]) of radius [r], in four curves. */
    private fun circle(cx: Float, cy: Float, r: Float): String {
        val k = r * 0.5523f
        return "M${cx - r} ${cy}C${cx - r} ${cy - k} ${cx - k} ${cy - r} $cx ${cy - r}" +
            "C${cx + k} ${cy - r} ${cx + r} ${cy - k} ${cx + r} ${cy}" +
            "C${cx + r} ${cy + k} ${cx + k} ${cy + r} $cx ${cy + r}" +
            "C${cx - k} ${cy + r} ${cx - r} ${cy + k} ${cx - r} ${cy}Z"
    }
}
