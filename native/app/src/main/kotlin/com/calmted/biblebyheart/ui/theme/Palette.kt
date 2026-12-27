package com.calmted.biblebyheart.ui.theme

import java.time.LocalDate

/**
 * The colors of one appearance, as ARGB ints. Plain numbers, so the palettes can be checked in
 * unit tests without the Android framework.
 */
data class Palette(
    /** Behind everything. */
    val background: Int,
    /** Cards, inputs and other raised parts. */
    val surface: Int,
    /** A translucent layer that dims the screen behind a sheet or dialog. */
    val backdrop: Int,
    val text: Int,
    val textSecond: Int,
    /** Amber, red at Easter, for text and small marks on the background and surfaces. */
    val accent: Int,
    /** A red, amber at Easter, for guidance that something needs attention, such as repeating. */
    val attention: Int,
    /** The accent gradient on filled buttons and marks, running top to bottom. */
    val gradientTop: Int,
    val gradientBottom: Int,
    /** Text and icons on the accent gradient. */
    val onAccent: Int,
    /** The red gradient, amber at Easter, on filled buttons for destructive actions. */
    val dangerTop: Int,
    val dangerBottom: Int,
    /** A mark that is not filled yet, such as an untrained day or an unreached level. */
    val emptyMark: Int,
    /** The yellow of the milestone cup. */
    val trophy: Int,
) {
    /**
     * Text on the accent gradient drawn at [share] of its strength, as a calendar's day is: pale
     * fills take the usual text, deep ones [onAccent].
     */
    fun onAccent(share: Float): Int = if (share >= DEEP_FILL) onAccent else text

    /**
     * This palette with red in the amber's place. What asks for attention and what removes
     * something take the amber instead, so they are still told apart from everything else.
     */
    private fun red(accent: Int, gradientTop: Int, gradientBottom: Int) = copy(
        accent = accent,
        attention = this.accent,
        gradientTop = gradientTop,
        gradientBottom = gradientBottom,
        onAccent = ON_RED,
        dangerTop = this.gradientTop,
        dangerBottom = this.gradientBottom,
    )

    companion object {
        /** The share of the gradient's strength from which its own text reads better than the usual one. */
        private const val DEEP_FILL = 0.6f

        /** The light text on the deep red. */
        private const val ON_RED = 0xFFFFF6EE.toInt()

        /** The gradient is deep enough for the light text on filled buttons. */
        val DARK = Palette(
            background = 0xFF2A2622.toInt(),
            surface = 0xFF332E28.toInt(),
            backdrop = 0x992A2622.toInt(),
            text = 0xFFF2ECE4.toInt(),
            textSecond = 0xFFA89F94.toInt(),
            accent = 0xFFE8A23A.toInt(),
            attention = 0xFFE5534B.toInt(),
            gradientTop = 0xFFB07318.toInt(),
            gradientBottom = 0xFFB35A1C.toInt(),
            onAccent = 0xFFF2ECE4.toInt(),
            dangerTop = 0xFFE53B3B.toInt(),
            dangerBottom = 0xFFC8383F.toInt(),
            emptyMark = 0xFF4A433B.toInt(),
            trophy = 0xFFFFC814.toInt(),
        )

        /** Text colors are darker than the gradient, so they read on the white background. */
        val LIGHT = Palette(
            background = 0xFFFFFFFF.toInt(),
            surface = 0xFFF8F3EA.toInt(),
            backdrop = 0x99E8DFD2.toInt(),
            text = 0xFF3A322A.toInt(),
            textSecond = 0xFF7A6E62.toInt(),
            accent = 0xFF9A5A00.toInt(),
            attention = 0xFFC0392B.toInt(),
            gradientTop = 0xFFFFD66E.toInt(),
            gradientBottom = 0xFFFFA94D.toInt(),
            onAccent = 0xFF3A322A.toInt(),
            dangerTop = 0xFFE77D7B.toInt(),
            dangerBottom = 0xFFE49278.toInt(),
            emptyMark = 0xFFDDD2C1.toInt(),
            trophy = 0xFFF0B400.toInt(),
        )

        /** The colors on Good Friday and the Saturday after it: a deep red, as of blood. */
        val DARK_RED = DARK.red(
            accent = 0xFFDE4249.toInt(), gradientTop = 0xFF8E1019.toInt(), gradientBottom = 0xFFB51820.toInt(),
        )
        val LIGHT_RED = LIGHT.red(
            accent = 0xFF750A12.toInt(), gradientTop = 0xFFB5121C.toInt(), gradientBottom = 0xFF8E0D17.toInt(),
        )

        /** The colors of the appearance on [day]; every theme takes its palette here. */
        fun of(isDark: Boolean, day: LocalDate): Palette = when {
            Easter.isRed(day) -> if (isDark) DARK_RED else LIGHT_RED
            else -> if (isDark) DARK else LIGHT
        }
    }
}
