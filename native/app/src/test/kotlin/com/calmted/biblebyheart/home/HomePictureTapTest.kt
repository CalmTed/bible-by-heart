package com.calmted.biblebyheart.home

import org.junit.Assert.assertEquals
import org.junit.Test

class HomePictureTapTest {
    private val lineColor = 0xFF3A322A.toInt()

    @Test
    fun aTapEndsOnTheStillPictureInEveryKindAndState() {
        for (kind in HomePicture.Kind.entries) {
            for (trained in listOf(false, true)) {
                assertEquals(
                    "$kind trained=$trained",
                    HomePicture.of(kind, trained, lineColor),
                    HomePicture.tapEffect(kind, trained, lineColor).base,
                )
            }
        }
    }
}
