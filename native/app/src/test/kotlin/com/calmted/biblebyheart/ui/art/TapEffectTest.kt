package com.calmted.biblebyheart.ui.art

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TapEffectTest {
    private val line = 0xFF123456.toInt()

    @Test
    fun aTrackHoldsItsFirstValueBeforeAndItsLastValueAfterItsKeys() {
        val track = TapEffect.Track(TapEffect.Key(0.2f, 5f), TapEffect.Key(0.6f, 9f, TapEffect.Ease.LINEAR))
        assertEquals(5f, track.at(0f), 0f)
        assertEquals(9f, track.at(1f), 0f)
    }

    @Test
    fun aTrackBetweenKeysStartsAndEndsOnTheKeyValues() {
        val track = TapEffect.Track(TapEffect.Key(0f, 0f), TapEffect.Key(1f, 10f, TapEffect.Ease.LINEAR))
        assertEquals(0f, track.at(0f), 0f)
        assertEquals(5f, track.at(0.5f), 1e-5f)
        assertEquals(10f, track.at(1f), 0f)
    }

    @Test
    fun everyEasingStartsAtZeroAndEndsAtOne() {
        for (ease in TapEffect.Ease.values()) {
            assertEquals("$ease at 0", 0f, ease.of(0f), 1e-5f)
            assertEquals("$ease at 1", 1f, ease.of(1f), 1e-5f)
        }
    }

    @Test
    fun outBackOvershootsBeforeItSettles() {
        assertTrue(TapEffect.Ease.OUT_BACK.of(0.7f) > 1f)
    }

    @Test
    fun theSwordEffectEndsWithItsMovingPiecesHidden() {
        assertLayersHiddenAtEnd(Sword.tapEffect(trainedToday = true, lineColor = line))
        assertLayersHiddenAtEnd(Sword.tapEffect(trainedToday = false, lineColor = line))
    }

    @Test
    fun theMangerEffectEndsWithItsMovingPiecesHidden() {
        assertLayersHiddenAtEnd(Manger.tapEffect(trainedToday = true, lineColor = line))
        assertLayersHiddenAtEnd(Manger.tapEffect(trainedToday = false, lineColor = line))
    }

    @Test
    fun anEffectUsesTheArtworkCanvasAndDuration() {
        val effect = Sword.tapEffect(trainedToday = true, lineColor = line)
        assertEquals(Sword.WIDTH, effect.width, 0f)
        assertEquals(Sword.HEIGHT, effect.height, 0f)
        assertTrue(effect.durationMs in 500..3000)
        assertEquals(Sword.of(trainedToday = true, lineColor = line), effect.base)
    }

    private fun assertLayersHiddenAtEnd(effect: TapEffect) {
        assertTrue(effect.layers.isNotEmpty())
        for (layer in effect.layers) {
            assertEquals(0f, layer.alpha.at(1f), 1e-5f)
        }
    }
}
