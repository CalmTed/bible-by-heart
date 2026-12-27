package com.calmted.biblebyheart.home

import com.calmted.biblebyheart.data.WeeklyMetric
import com.calmted.biblebyheart.stats.DayTotal
import com.calmted.biblebyheart.stats.WeekTotals
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DaysLayoutTest {
    /** A Wednesday. */
    private val today = LocalDate.of(2026, 12, 9)

    /** [form]'s days up to [today], every one trained but Mondays. */
    private fun days(form: DaysForm) = HomeDays(
        form,
        (0L until form.weeks * 7L).map { i ->
            val date = WeekTotals.firstDay(today, form.weeks).plusDays(i)
            val trained = i % 7 != 0L && !date.isAfter(today)
            DayTotal(date, if (trained) (i % 5).toInt() + 1 else 0, trained)
        },
        WeeklyMetric.VERSES,
        today,
    )

    private fun layout(form: DaysForm, width: Float = 350f, height: Float = 260f) =
        DaysLayout(days(form), width, height, nameHeight = 16f, numberHeight = 16f, density = 1f)

    @Test
    fun aDaysNumberIsShownWholeUnderAThousand() {
        assertEquals("0", DaysLayout.number(0))
        assertEquals("999", DaysLayout.number(999))
    }

    @Test
    fun thousandsAreRoundedToAK() {
        assertEquals("1k", DaysLayout.number(1000))
        assertEquals("1k", DaysLayout.number(1499))
        assertEquals("2k", DaysLayout.number(1500))
        assertEquals("12k", DaysLayout.number(12_345))
    }

    @Test
    fun theBarsShowTheWholeWeekAndAHeatmapEndsToday() {
        assertEquals(7, layout(DaysForm.WEEK).boxes.size)
        assertEquals(31, layout(DaysForm.MONTH).boxes.size)
        assertEquals(108, layout(DaysForm.MONTHS).boxes.size)
        for (form in DaysForm.entries - DaysForm.WEEK) assertEquals(today, layout(form).boxes.last().day.date)
    }

    @Test
    fun everyDayStaysInsideTheChartAndApartFromTheOthers() {
        for (form in DaysForm.entries) for ((width, height) in listOf(350f to 260f, 280f to 130f, 700f to 500f)) {
            val boxes = layout(form, width, height).boxes
            for (box in boxes) {
                assertTrue("$form $width x $height: $box", box.left >= 0 && box.top >= 0 && box.right <= width && box.bottom <= height)
                assertTrue("$form $width x $height: $box", box.right > box.left && box.bottom > box.top)
            }
            for (a in boxes) for (b in boxes) if (a.day.date < b.day.date) {
                assertTrue("$form: $a over $b", a.right <= b.left || b.right <= a.left || a.bottom <= b.top || b.bottom <= a.top)
            }
        }
    }

    @Test
    fun theBiggestDaysBarIsTheTallestAndAnEmptyOneTheLowest() {
        val boxes = layout(DaysForm.WEEK).boxes
        assertEquals(136f, boxes.maxOf { it.bottom - it.top }, 0.01f)
        assertEquals(24f, boxes.first().let { it.bottom - it.top }, 0.01f)
    }

    @Test
    fun aTouchInTheMiddleOfATrainedDayFindsItAndAnEmptyDayDoesNotAnswer() {
        for (form in DaysForm.entries) {
            val layout = layout(form)
            for (box in layout.boxes) {
                val found = layout.dayAt((box.left + box.right) / 2, (box.top + box.bottom) / 2)
                assertEquals("$form", box.day.takeIf { it.trained }, found)
            }
        }
    }

    @Test
    fun aTouchOutsideTheDaysFindsNone() {
        for (form in DaysForm.entries) {
            val layout = layout(form)
            assertNull(layout.dayAt(-1f, 100f))
            assertNull(layout.dayAt(350f, 100f))
            assertNull(layout.dayAt(Float.NaN, Float.NaN))
        }
        assertNull("the name under a month's column is no day", layout(DaysForm.MONTH).dayAt(175f, 255f))
        assertNull(layout(DaysForm.MONTHS).dayAt(175f, 2f))
        assertNull(layout(DaysForm.WEEK, width = 0f).dayAt(0f, 0f))
    }

    @Test
    fun withNoRoomNothingIsDrawn() {
        for (form in DaysForm.entries) assertTrue(layout(form, height = 10f).boxes.isEmpty())
    }

    @Test
    fun theLeastHeightStillShowsEveryForm() {
        for (form in DaysForm.entries) {
            val least = layout(form).leastHeight
            assertTrue("$form: $least", least in 80f..130f)
            assertTrue("$form", layout(form, height = least).boxes.all { it.right - it.left >= 11f })
        }
    }

    @Test
    fun onALowScreenAMonthsColumnsKeepTheirWidthForTheNames() {
        val low = layout(DaysForm.MONTH, height = layout(DaysForm.MONTH).leastHeight)
        assertEquals(layout(DaysForm.MONTH).step, low.step, 0.01f)
    }

    @Test
    fun theDaysGrowInFromTheOldestToTheirFullSize() {
        for (form in DaysForm.entries) {
            val layout = layout(form)
            val last = layout.boxes.lastIndex
            assertEquals(layout.boxes[last], layout.grown(last, 1f))
            val half = layout.grown(0, 0.5f).let { it.bottom - it.top } / layout.boxes[0].let { it.bottom - it.top }
            val lastHalf = layout.grown(last, 0.5f).let { it.bottom - it.top } / layout.boxes[last].let { it.bottom - it.top }
            assertTrue("$form", half >= lastHalf)
        }
        assertEquals("a bar starts as an empty day's", 24f, layout(DaysForm.WEEK).grown(4, 0f).let { it.bottom - it.top }, 0.01f)
        assertEquals("a cell starts from nothing", 0f, layout(DaysForm.MONTH).grown(4, 0f).let { it.bottom - it.top }, 0.01f)
    }

    @Test
    fun aChangingDayGoesFromItsOldPlaceToItsNewOne() {
        val from = layout(DaysForm.WEEK).boxes[2]
        val to = layout(DaysForm.MONTH).boxes.last()
        assertEquals(from.day.date, to.day.date)
        assertEquals(from.left, DaysLayout.between(from, to, 0f).left, 0.01f)
        assertEquals(to.copy(), DaysLayout.between(from, to, 1f))
    }
}
