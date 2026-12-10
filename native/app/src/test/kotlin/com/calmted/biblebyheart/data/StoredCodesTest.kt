package com.calmted.biblebyheart.data

import com.calmted.biblebyheart.ui.AppLanguage
import com.calmted.biblebyheart.ui.theme.Theme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The codes enums are stored by. A stored code must keep reading back as the same value, and
 * two values must never share one.
 */
class StoredCodesTest {
    private fun <E, C> assertRoundTrip(entries: List<E>, code: (E) -> C, of: (C) -> E?) {
        assertEquals("codes are unique", entries.size, entries.map(code).toSet().size)
        entries.forEach { assertEquals(it, of(code(it))) }
    }

    @Test
    fun everyCodeReadsBackAsItsValue() {
        assertRoundTrip(PassageLevel.entries, { it.number }, PassageLevel::of)
        assertRoundTrip(TestLevel.entries, { it.code }, TestLevel::of)
        assertRoundTrip(PassageOrder.entries, { it.code }, PassageOrder::of)
        assertRoundTrip(TestErrorKind.entries, { it.code }, TestErrorKind::of)
        assertRoundTrip(WeeklyMetric.entries, { it.code }, WeeklyMetric::of)
        assertRoundTrip(ScriptureSize.entries, { it.code }, ScriptureSize::of)
        assertRoundTrip(Settings.Key.entries, { it.code }, Settings.Key::of)
        assertRoundTrip(Theme.Appearance.entries, { it.code }, Theme.Appearance::of)
        assertRoundTrip(AppLanguage.entries, { it.code }, AppLanguage::of)
    }

    @Test
    fun unknownCodesReadAsNothing() {
        assertNull(PassageLevel.of(0))
        assertNull(TestLevel.of(12))
        assertNull(PassageOrder.of("errors"))
        assertNull(ScriptureSize.of("huge"))
        assertNull(Settings.Key.of("theme"))
        assertNull(Theme.Appearance.of("SYSTEM"))
        assertNull(AppLanguage.of("ru"))
    }

    @Test
    fun storedCodesStayAsTheOldAppWroteThem() {
        assertEquals(listOf(1, 2, 3, 4, 5), PassageLevel.entries.map { it.number })
        assertEquals(listOf(10, 11, 20, 21, 30, 32, 40, 50), TestLevel.entries.map { it.code })
    }

    @Test
    fun eachTestLevelBelongsToThePassageLevelOfItsTens() {
        TestLevel.entries.forEach { assertEquals(it.code / 10, it.passageLevel.number) }
    }
}
