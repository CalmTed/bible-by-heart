package com.calmted.biblebyheart.ui.kit

import android.view.MotionEvent
import org.junit.Assert.assertEquals
import org.junit.Test

class TouchPointTest {
    @Test
    fun aTapStartsWhereTheFingerLifted() {
        val touch = TouchPoint()
        touch.record(MotionEvent.ACTION_DOWN, 10f, 20f, 200, 40)
        touch.record(MotionEvent.ACTION_UP, 30f, 25f, 200, 40)
        assertEquals(Pair(30f, 25f), touch.take(200, 40))
    }

    @Test
    fun aClickWithNoFingerStartsInTheMiddle() {
        assertEquals(Pair(100f, 20f), TouchPoint().take(200, 40))
    }

    @Test
    fun aTouchIsUsedOnceSoALaterKeyboardClickStartsInTheMiddle() {
        val touch = TouchPoint()
        touch.record(MotionEvent.ACTION_UP, 5f, 5f, 200, 40)
        touch.take(200, 40)
        assertEquals(Pair(100f, 20f), touch.take(200, 40))
    }

    @Test
    fun aCancelledTouchIsForgotten() {
        val touch = TouchPoint()
        touch.record(MotionEvent.ACTION_DOWN, 5f, 5f, 200, 40)
        touch.record(MotionEvent.ACTION_CANCEL, 0f, 0f, 200, 40)
        assertEquals(Pair(100f, 20f), touch.take(200, 40))
    }

    @Test
    fun aFingerLiftedOutsideClicksNothingSoItsTouchIsForgotten() {
        val touch = TouchPoint()
        touch.record(MotionEvent.ACTION_DOWN, 5f, 5f, 200, 40)
        touch.record(MotionEvent.ACTION_UP, 5f, 90f, 200, 40)
        assertEquals(Pair(100f, 20f), touch.take(200, 40))
    }
}
