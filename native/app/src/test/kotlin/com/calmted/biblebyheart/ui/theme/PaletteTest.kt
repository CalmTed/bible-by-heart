package com.calmted.biblebyheart.ui.theme

import com.calmted.biblebyheart.stats.Heatmap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.math.pow

class PaletteTest {
    private val palettes = mapOf(
        "dark" to Palette.DARK, "light" to Palette.LIGHT,
        "dark red" to Palette.DARK_RED, "light red" to Palette.LIGHT_RED,
    )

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
                val ratio = contrast(palette.onAccent, stop)
                assertTrue("text on gradient in $appearance: $ratio", ratio >= 3.0)
            }
        }
    }

    /** A calendar's day is the gradient at a share of its strength over the background. */
    @Test
    fun aCalendarsDayReadsAtEveryShade() {
        for ((appearance, palette) in palettes) for (stop in listOf(palette.gradientTop, palette.gradientBottom)) {
            for (percent in 0..100) {
                val share = percent / 100f
                val ratio = contrast(palette.onAccent(share), blend(palette.background, stop, share))
                assertTrue("$appearance at $share: $ratio", ratio >= 3.0)
            }
        }
    }

    /** A day of more verses is always further from the empty mark: darker on white, brighter on dark. */
    @Test
    fun theRedsHeatmapGrowsWithEveryTone() {
        val light = (0..Heatmap.TONES).map { luminance(Heatmap.color(Palette.LIGHT_RED, it)) }
        assertEquals(light.sortedDescending(), light)
        val dark = (1..Heatmap.TONES).map { luminance(Heatmap.color(Palette.DARK_RED, it)) }
        assertEquals(dark.sorted(), dark)
    }

    /** In the usual colors the text on the accent is the usual text. */
    @Test
    fun onlyTheDeepRedHasATextOfItsOwn() {
        for (palette in listOf(Palette.DARK, Palette.LIGHT)) assertEquals(palette.text, palette.onAccent)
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
    fun attentionAndDangerAreToldApartFromTheAccentByRedAndAmber() {
        for ((appearance, palette) in palettes) {
            val warning = listOf(palette.attention, palette.dangerTop, palette.dangerBottom)
            val accent = listOf(palette.accent, palette.gradientTop, palette.gradientBottom)
            val (reds, ambers) = if (appearance.endsWith("red")) accent to warning else warning to accent
            for (red in reds) assertTrue("red in $appearance: ${hue(red)}", hue(red) in -15.0..16.0)
            for (amber in ambers) assertTrue("amber in $appearance: ${hue(amber)}", hue(amber) in 22.0..50.0)
        }
    }

    @Test
    fun redTakesTheAmbersPlaceFromGoodFridayToEasterSundayOnly() {
        val friday = LocalDate.of(2027, 3, 26)
        for (day in listOf(friday, friday.plusDays(1), friday.plusDays(2))) {
            assertEquals(Palette.LIGHT_RED, Palette.of(isDark = false, day))
            assertEquals(Palette.DARK_RED, Palette.of(isDark = true, day))
        }
        for (day in listOf(friday.minusDays(1), friday.plusDays(3))) {
            assertEquals(Palette.LIGHT, Palette.of(isDark = false, day))
            assertEquals(Palette.DARK, Palette.of(isDark = true, day))
        }
    }

    @Test
    fun onlyTheAccentAndTheWarningsChangeInTheRedDays() {
        for ((usual, red) in listOf(Palette.DARK to Palette.DARK_RED, Palette.LIGHT to Palette.LIGHT_RED)) {
            assertEquals(
                usual,
                red.copy(
                    accent = usual.accent, attention = usual.attention,
                    gradientTop = usual.gradientTop, gradientBottom = usual.gradientBottom, onAccent = usual.onAccent,
                    dangerTop = usual.dangerTop, dangerBottom = usual.dangerBottom,
                ),
            )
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
