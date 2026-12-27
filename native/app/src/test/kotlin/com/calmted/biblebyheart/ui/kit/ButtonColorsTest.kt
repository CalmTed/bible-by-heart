package com.calmted.biblebyheart.ui.kit

import com.calmted.biblebyheart.ui.kit.Button.Colors
import com.calmted.biblebyheart.ui.kit.Button.Kind
import com.calmted.biblebyheart.ui.theme.Palette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ButtonColorsTest {
    private val palettes = listOf(Palette.DARK, Palette.LIGHT, Palette.DARK_RED, Palette.LIGHT_RED)

    @Test
    fun primaryIsFilledWithTheAccentGradient() {
        for (p in palettes) {
            assertEquals(Colors(p.gradientTop, p.gradientBottom, false, p.onAccent), Colors.of(Kind.PRIMARY, true, p))
        }
    }

    @Test
    fun secondaryHasTheGradientOutline() {
        for (p in palettes) {
            assertEquals(Colors(p.gradientTop, p.gradientBottom, true, p.text), Colors.of(Kind.SECONDARY, true, p))
        }
    }

    @Test
    fun dangerIsFilledWithItsOwnGradient() {
        for (p in palettes) {
            assertEquals(Colors(p.dangerTop, p.dangerBottom, false, p.text), Colors.of(Kind.DANGER, true, p))
        }
    }

    /** A disabled button never shows the accent or the red, so it never looks like an invitation. */
    @Test
    fun aDisabledButtonOfAnyKindIsAQuietFlatPlate() {
        for (p in palettes) {
            val loud = setOf(p.gradientTop, p.gradientBottom, p.dangerTop, p.dangerBottom)
            for (kind in Kind.entries) {
                val colors = Colors.of(kind, false, p)
                assertFalse("$kind outlined", colors.outlined)
                assertTrue("$kind fill", colors.top !in loud && colors.bottom !in loud)
                // The plate is the empty-mark gray, which shows on the background and on cards.
                assertEquals("$kind plate", Pair(p.emptyMark, p.emptyMark), Pair(colors.top, colors.bottom))
                assertEquals("$kind label", p.textSecond, colors.text)
            }
        }
    }
}
