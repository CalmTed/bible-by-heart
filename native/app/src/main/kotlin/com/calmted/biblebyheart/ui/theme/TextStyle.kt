package com.calmted.biblebyheart.ui.theme

import com.calmted.biblebyheart.data.ScriptureSize

/** How a piece of text is set. Sizes are in sp, so they follow the phone's font size. */
data class TextStyle(
    val font: Font,
    val sizeSp: Float,
    val allCaps: Boolean = false,
    /** Extra space between letters, in ems. */
    val letterSpacing: Float = 0f,
    /** Line height as a multiple of the font's own. */
    val lineSpacing: Float = 1f,
    /** Scripture text: its size follows the person's scripture size setting. */
    val scripture: Boolean = false,
) {
    enum class Font { SANS, SANS_MEDIUM, SANS_BOLD }

    /**
     * The size in sp at [scriptureSize]. Scripture scales by the setting's size against the
     * medium one, so the scripture styles keep their order at every setting.
     */
    fun sizeSp(scriptureSize: ScriptureSize): Float =
        if (scripture) sizeSp * scriptureSize.sp / SCRIPTURE.sizeSp else sizeSp

    companion object {
        /** A small heading above a group, such as the day of the week. */
        val OVERLINE = TextStyle(Font.SANS_MEDIUM, 13f, allCaps = true, letterSpacing = 0.06f)

        /** The app's name under home's picture. */
        val DISPLAY = TextStyle(Font.SANS_BOLD, 34f)

        /** A screen's heading: bold and uppercase. */
        val TITLE = TextStyle(Font.SANS_BOLD, 24f, allCaps = true)

        /** The heading of a card. */
        val HEADING = TextStyle(Font.SANS_MEDIUM, 20f)

        val BODY = TextStyle(Font.SANS, 15f)

        /** Body text that stands out in a row, such as an address. */
        val BODY_STRONG = TextStyle(Font.SANS_MEDIUM, 15f)

        /** Small text: tags, day letters, hints. */
        val CAPTION = TextStyle(Font.SANS, 13f)

        /** Small text that marks the current one in a row, such as today. */
        val CAPTION_STRONG = TextStyle(Font.SANS_MEDIUM, 13f)

        val BUTTON = TextStyle(Font.SANS_MEDIUM, 16f)

        /** Scripture to read: the interface's sans, set apart by a larger size and airy lines. */
        val SCRIPTURE = TextStyle(Font.SANS, 19f, lineSpacing = 1.4f, scripture = true)

        /** Scripture on a card among others, a little smaller than scripture to read. */
        val SCRIPTURE_CARD = TextStyle(Font.SANS, 16f, lineSpacing = 1.4f, scripture = true)

        /** A passage's address heading its card: uppercase, as the address stands on its own. */
        val ADDRESS = TextStyle(Font.SANS_MEDIUM, 16f, allCaps = true, letterSpacing = 0.02f)

        /** An address standing alone as a test's question: large, bold and uppercase. */
        val ADDRESS_LARGE = TextStyle(Font.SANS_BOLD, 30f, allCaps = true)

        /** Scripture being typed, a little smaller so a line holds more of it. */
        val SCRIPTURE_INPUT = TextStyle(Font.SANS, 18f, lineSpacing = 1.25f, scripture = true)
    }
}
