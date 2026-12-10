package com.calmted.biblebyheart.ui.theme

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class PaletteTest {
    private val palettes = mapOf("dark" to Palette.DARK, "light" to Palette.LIGHT)

    /** The WCAG contrast ratio of two opaque colors, from 1 (same) to 21 (black on white). */
    private fun contrast(a: Int, b: Int): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    private fun luminance(color: Int): Double {
        fun channel(shift: Int): Double {
            val c = ((color shr shift) and 0xFF) / 255.0
            return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
    }

    private fun assertContrast(name: String, minimum: Double, pick: (Palette) -> Int) {
        for ((appearance, palette) in palettes) {
            for (ground in listOf(palette.background, palette.surface)) {
                val ratio = contrast(pick(palette), ground)
                assertTrue("$name in $appearance: $ratio < $minimum", ratio >= minimum)
            }
        }
    }

    @Test
    fun textReadsOnBackgroundAndSurfaces() = assertContrast("text", 4.5) { it.text }

    @Test
    fun secondTextReadsOnBackgroundAndSurfaces() = assertContrast("textSecond", 3.0) { it.textSecond }

    @Test
    fun accentReadsOnBackgroundAndSurfaces() = assertContrast("accent", 3.0) { it.accent }

    @Test
    fun attentionReadsOnBackgroundAndSurfaces() = assertContrast("attention", 3.0) { it.attention }

    @Test
    fun textReadsOnBothEndsOfTheFilledGradient() {
        for ((appearance, palette) in palettes) {
            for (stop in listOf(palette.gradientTop, palette.gradientBottom)) {
                val ratio = contrast(palette.text, stop)
                assertTrue("text on gradient in $appearance: $ratio", ratio >= 3.0)
            }
        }
    }

    @Test
    fun textReadsOnBothEndsOfTheDangerGradient() {
        for ((appearance, palette) in palettes) {
            for (stop in listOf(palette.dangerTop, palette.dangerBottom)) {
                val ratio = contrast(palette.text, stop)
                assertTrue("text on danger in $appearance: $ratio", ratio >= 3.0)
            }
        }
    }

    /** Empty marks are light, yet still show as shapes on the white background and on cards. */
    @Test
    fun emptyMarksShowOnBackgroundAndSurfaces() = assertContrast("emptyMark", 1.3) { it.emptyMark }

    /** The milestone cup is a plain yellow that still shows as a shape on the background and on cards. */
    @Test
    fun theTrophyIsAYellowThatShows() {
        assertContrast("trophy", 1.5) { it.trophy }
        for ((appearance, palette) in palettes) {
            assertTrue("trophy hue in $appearance: ${hue(palette.trophy)}", hue(palette.trophy) in 40.0..60.0)
        }
    }

    /** Disabled buttons and tag chips put the second text on the empty-mark gray. */
    @Test
    fun secondTextReadsOnEmptyMarks() {
        for ((appearance, palette) in palettes) {
            val ratio = contrast(palette.textSecond, palette.emptyMark)
            assertTrue("textSecond on emptyMark in $appearance: $ratio", ratio >= 3.0)
        }
    }

    /** The hue in degrees; reds just below 360 come out negative, so every red sits near 0. */
    private fun hue(color: Int): Double {
        val r = (color shr 16) and 0xFF
        val g = (color shr 8) and 0xFF
        val b = color and 0xFF
        val max = maxOf(r, g, b)
        val span = (max - minOf(r, g, b)).toDouble()
        val h = when (max) {
            r -> 60 * (g - b) / span
            g -> 60 * (2 + (b - r) / span)
            else -> 60 * (4 + (r - g) / span)
        }
        return if (h > 300) h - 360 else h
    }

    @Test
    fun attentionAndDangerAreRedsApartFromTheAmber() {
        for ((appearance, palette) in palettes) {
            for (red in listOf(palette.attention, palette.dangerTop, palette.dangerBottom)) {
                assertTrue("red in $appearance: ${hue(red)}", hue(red) in -15.0..16.0)
            }
            for (amber in listOf(palette.accent, palette.gradientTop, palette.gradientBottom)) {
                assertTrue("amber in $appearance: ${hue(amber)}", hue(amber) in 22.0..50.0)
            }
        }
    }

    @Test
    fun lightBackgroundIsWhite() = assertTrue(Palette.LIGHT.background == 0xFFFFFFFF.toInt())

    @Test
    fun everyColorButTheBackdropIsOpaque() {
        for ((appearance, palette) in palettes) {
            val opaque = listOf(
                palette.background, palette.surface, palette.text, palette.textSecond,
                palette.accent, palette.attention, palette.gradientTop, palette.gradientBottom,
                palette.dangerTop, palette.dangerBottom, palette.emptyMark,
            )
            for (color in opaque) {
                assertTrue("$appearance has a translucent color", color ushr 24 == 0xFF)
            }
            assertTrue("$appearance backdrop is opaque", palette.backdrop ushr 24 < 0xFF)
        }
    }
}
