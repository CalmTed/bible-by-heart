package com.calmted.biblebyheart.home

import com.calmted.biblebyheart.ui.art.Manger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeScreenTest {
    @Test
    fun onAPhoneThePictureIsAFifthOfTheHeight() {
        // 1080 by 2400 pixels at 2.625 pixels per dp: a fifth of the height fits the width easily.
        assertEquals(480, HomeScreen.logoHeight(1080, 2400, 2.625f))
    }

    @Test
    fun onANarrowTallScreenThePictureStaysNarrowerThanTheColumn() {
        // A fifth of 2400 pixels would be wider than the 720 pixels of the screen less its sides.
        val density = 2f
        val height = HomeScreen.logoHeight(720, 2400, density)
        val width = height * Manger.WIDTH / Manger.HEIGHT
        assertTrue(width <= 720 - 40 * density)
        assertTrue(height < 2400 / 5)
    }

    @Test
    fun onATinyScreenThePictureKeepsItsSmallestSize() {
        assertEquals(96, HomeScreen.logoHeight(320, 300, 1f))
    }

    @Test
    fun barsWithRoomEnoughLeaveThePictureAsItIs() {
        assertEquals(240, HomeScreen.shrunkLogo(logo = 240, chart = 200, least = 120, gone = 96))
    }

    @Test
    fun barsShortOfRoomTakeItFromThePicture() {
        // The bars lack 70 pixels: the picture gives them up.
        assertEquals(170, HomeScreen.shrunkLogo(logo = 240, chart = 50, least = 120, gone = 96))
    }

    @Test
    fun aPictureThatWouldBeAStampIsLeftOut() {
        assertEquals(0, HomeScreen.shrunkLogo(logo = 140, chart = 50, least = 120, gone = 96))
    }

    @Test
    fun aPictureLeftOutStaysOut() {
        assertEquals(0, HomeScreen.shrunkLogo(logo = 0, chart = 10, least = 120, gone = 96))
    }
}
