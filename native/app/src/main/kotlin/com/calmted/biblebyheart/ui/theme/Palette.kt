package com.calmted.biblebyheart.ui.theme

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
    /** Green for text and small marks on the background and surfaces. */
    val accent: Int,
    /** A warm color for guidance that something needs attention, such as repeating. */
    val attention: Int,
    /** The accent gradient on filled buttons and marks, running top to bottom. */
    val gradientTop: Int,
    val gradientBottom: Int,
    /** The red gradient on filled buttons for destructive actions. */
    val dangerTop: Int,
    val dangerBottom: Int,
) {
    companion object {
        val DARK = Palette(
            background = 0xFF272A27.toInt(),
            surface = 0xFF2C302C.toInt(),
            backdrop = 0x99272A27.toInt(),
            text = 0xFFECECEC.toInt(),
            textSecond = 0xFFA0A0A0.toInt(),
            accent = 0xFF1A9E37.toInt(),
            attention = 0xFFE5633B.toInt(),
            gradientTop = 0xFF1A9E37.toInt(),
            gradientBottom = 0xFF1A869E.toInt(),
            dangerTop = 0xFFE53B3B.toInt(),
            dangerBottom = 0xFFE5633B.toInt(),
        )

        /** Text colors are darker than the gradient, so they read on the light background. */
        val LIGHT = Palette(
            background = 0xFFE0EEE0.toInt(),
            surface = 0xFFD0DDD0.toInt(),
            backdrop = 0x99E9E9E9.toInt(),
            text = 0xFF323933.toInt(),
            textSecond = 0xFF6F7670.toInt(),
            accent = 0xFF3F8A1C.toInt(),
            attention = 0xFFC25A3A.toInt(),
            gradientTop = 0xFFE7DF0B.toInt(),
            gradientBottom = 0xFF7FDE34.toInt(),
            dangerTop = 0xFFE77D7B.toInt(),
            dangerBottom = 0xFFE49278.toInt(),
        )
    }
}
