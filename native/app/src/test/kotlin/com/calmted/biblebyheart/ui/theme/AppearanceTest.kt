package com.calmted.biblebyheart.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class AppearanceTest {
    @Test
    fun systemFollowsThePhone() {
        assertEquals(true, Theme.Appearance.SYSTEM.isDark(systemIsDark = true))
        assertEquals(false, Theme.Appearance.SYSTEM.isDark(systemIsDark = false))
    }

    @Test
    fun aChosenAppearanceIgnoresThePhone() {
        for (systemIsDark in listOf(true, false)) {
            assertEquals(false, Theme.Appearance.LIGHT.isDark(systemIsDark))
            assertEquals(true, Theme.Appearance.DARK.isDark(systemIsDark))
        }
    }
}
