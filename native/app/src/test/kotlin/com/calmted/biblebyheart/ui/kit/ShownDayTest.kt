package com.calmted.biblebyheart.ui.kit

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ShownDayTest {
    private val kyiv = ZoneId.of("Europe/Kyiv")
    private val hour = 3_600_000L

    private fun at(text: String, zone: ZoneId = kyiv) = LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun theDayIsAnotherFromMidnightOn() {
        val evening = at("2026-12-19T23:59:59")
        val shown = ShownDay.at(evening, kyiv)
        assertEquals(LocalDate.of(2026, 12, 19), shown.date)
        assertEquals(1_000L, shown.endsIn(evening))
        assertEquals(shown, ShownDay.at(evening + 999, kyiv))
        assertNotEquals(shown, ShownDay.at(evening + 1_000, kyiv))
    }

    @Test
    fun theDaysTheClocksChangeOnAreAnHourShorterAndLonger() {
        val spring = at("2026-03-29T00:00:00")
        assertEquals(23 * hour, ShownDay.at(spring, kyiv).endsIn(spring))
        val autumn = at("2026-10-25T00:00:00")
        assertEquals(25 * hour, ShownDay.at(autumn, kyiv).endsIn(autumn))
    }

    @Test
    fun aDayWithNoMidnightBeginsWithItsFirstHour() {
        val saoPaulo = ZoneId.of("America/Sao_Paulo")
        val evening = at("2018-11-03T23:00:00", saoPaulo)
        assertEquals(hour, ShownDay.at(evening, saoPaulo).endsIn(evening))
    }

    @Test
    fun anotherTimeZoneIsAnotherDayToShow() {
        val noon = at("2026-12-19T12:00:00")
        assertNotEquals(ShownDay.at(noon, kyiv), ShownDay.at(noon, ZoneId.of("Europe/Warsaw")))
    }

    @Test
    fun anEndedDayIsLookedAtAgainAtOnce() {
        val evening = at("2026-12-19T23:00:00")
        assertEquals(1L, ShownDay.at(evening, kyiv).endsIn(evening + 5 * hour))
    }
}
