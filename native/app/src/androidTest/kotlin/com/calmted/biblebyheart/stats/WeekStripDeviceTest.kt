package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.DeviceTestRunner
import com.calmted.biblebyheart.ui.theme.Theme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.time.LocalDate

/** A tap on the week strip opens a trained day; a day with nothing trained does nothing, as a swipe passes it by. */
class WeekStripDeviceTest {
    private val context = DeviceTestRunner.appContext
    private val theme = Theme.of(context)

    @Test
    fun onlyATrainedDayOpensOnATap() {
        val tapped = mutableListOf<LocalDate>()
        val strip = WeekStrip(context, { theme }, FrameClock({}, { 0L })) { tapped += it }
        val monday = LocalDate.of(2026, 12, 7)
        val wednesday = monday.plusDays(2)
        strip.show(monday, setOf(monday, wednesday))

        val cells = (0 until strip.childCount).map(strip::getChildAt)
        cells.forEach { it.performClick() }

        assertEquals(listOf(monday, wednesday), tapped)
        assertFalse("a day not trained is offered as a button", cells[1].isClickable)
    }
}
