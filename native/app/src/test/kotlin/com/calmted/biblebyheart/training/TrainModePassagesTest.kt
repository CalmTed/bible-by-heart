package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.PassageOrder
import com.calmted.biblebyheart.data.Tag
import com.calmted.biblebyheart.data.TrainMode
import com.calmted.biblebyheart.home.HomeTrainMode
import com.calmted.biblebyheart.translations.ShippedTranslations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrainModePassagesTest {
    private fun passage(
        id: String,
        translationId: String? = ShippedTranslations.KJV,
        tags: List<String> = emptyList(),
        maxLevel: PassageLevel = PassageLevel.ONE,
    ) = Passage(
        id = id, updatedAt = 1L, createdAt = 1L, translationId = translationId, address = Address(42, 3, 16),
        text = "For God so loved the world.", tagIds = tags, level = maxLevel, maxLevel = maxLevel,
    )

    private fun mode(
        id: String = "m",
        translationId: String? = null,
        include: List<String> = emptyList(),
        exclude: List<String> = emptyList(),
        testAsLevel: PassageLevel? = null,
        sessionLength: Int? = TrainMode.DEFAULT_SESSION_LENGTH,
        enabled: Boolean = true,
    ) = TrainMode(
        id = id, updatedAt = 1L, name = id, enabled = enabled, sessionLength = sessionLength, translationId = translationId,
        includeTagIds = include, excludeTagIds = exclude, testAsLevel = testAsLevel,
    )

    @Test
    fun theCountsLeaveOutArchivedPassagesAsTheSessionDoes() {
        val tags = listOf(Tag("a", 1L, name = Tag.ARCHIVED_NAME), Tag("g", 1L, name = "Gospel"))
        val passages = listOf(passage("p1"), passage("p2", tags = listOf("a")), passage("p3", tags = listOf("g", "a")), passage("p4", tags = listOf("g")))
        val trainable = TrainModePassages.unarchived(passages, tags)
        assertEquals(listOf("p1", "p4"), trainable.map { it.id })
        assertEquals(2, TrainModePassages.count(mode(), trainable, developerMode = false))
    }

    @Test
    fun aModeWithoutATranslationTakesEveryTranslationAndOneWithItOnlyThatOne() {
        val typed = passage("typed", translationId = null)
        assertTrue(TrainModePassages.takes(mode(), typed, developerMode = false))
        assertTrue(TrainModePassages.takes(mode(translationId = ShippedTranslations.KJV), passage("kjv"), false))
        assertFalse(TrainModePassages.takes(mode(translationId = ShippedTranslations.KJV), typed, false))
        assertFalse(TrainModePassages.takes(mode(translationId = ShippedTranslations.TURKONIAK), passage("kjv"), false))
    }

    @Test
    fun aPassageNeedsEveryIncludedTagAndNoneOfTheLeftOutOnes() {
        val both = passage("both", tags = listOf("psalms", "morning"))
        val one = passage("one", tags = listOf("psalms"))
        assertTrue(TrainModePassages.takes(mode(include = listOf("psalms", "morning")), both, false))
        assertFalse(TrainModePassages.takes(mode(include = listOf("psalms", "morning")), one, false))
        assertFalse(TrainModePassages.takes(mode(exclude = listOf("morning", "archived")), both, false))
        assertTrue(TrainModePassages.takes(mode(exclude = listOf("morning", "archived")), one, false))
    }

    @Test
    fun testingAtASetLevelTakesOnlyPassagesThatEarnedItUnlessInDeveloperMode() {
        val three = mode(testAsLevel = PassageLevel.THREE)
        assertFalse(TrainModePassages.takes(three, passage("two", maxLevel = PassageLevel.TWO), false))
        assertTrue(TrainModePassages.takes(three, passage("three", maxLevel = PassageLevel.THREE), false))
        assertTrue(TrainModePassages.takes(three, passage("two", maxLevel = PassageLevel.TWO), developerMode = true))
    }

    @Test
    fun theCountStopsAtTheSessionLengthOrAtAHundredWhenThereIsNone() {
        val many = (1..150).map { passage("p$it") }
        assertEquals(10, TrainModePassages.count(mode(), many, false))
        assertEquals(TrainModePassages.MOST, TrainModePassages.count(mode(sessionLength = null), many, false))
        assertEquals(3, TrainModePassages.count(mode(sessionLength = null), many.take(3), false))
        assertEquals(2, TrainModePassages.count(mode(), many.take(2), false))
    }

    @Test
    fun aTurnedOffModeTakesNothing() {
        assertEquals(0, TrainModePassages.count(mode(enabled = false), listOf(passage("p")), false))
    }

    @Test
    fun homeListsOnlyTheTurnedOnModesInTheirOrderWithWhatEachTakes() {
        val passages = listOf(passage("a", tags = listOf("psalms")), passage("b"))
        val listed = HomeTrainMode.listOf(
            listOf(mode("all"), mode("off", enabled = false), mode("psalms", include = listOf("psalms")), mode("none", include = listOf("x"))),
            passages, developerMode = false,
        )
        assertEquals(
            listOf(HomeTrainMode("all", "all", 2), HomeTrainMode("psalms", "psalms", 1), HomeTrainMode("none", "none", 0)),
            listed,
        )
    }

    private val day = 24 * 60 * 60 * 1000L

    private fun dated(id: String, created: Long = 1L, every: Int? = null, address: Address = Address(42, 3, 16), level: PassageLevel = PassageLevel.ONE) =
        passage(id, maxLevel = level).copy(createdAt = created, repeatEveryDays = every, repeatReminderOn = every != null, address = address)

    @Test
    fun oldestTrainedTakesTheDuePassagesFirstThenTheOnesTrainedLongestAgo() {
        val now = 10 * day + 5
        val due = dated("due", every = 2)
        val notDue = dated("notDue", every = 30)
        val old = dated("old")
        val fresh = dated("fresh")
        val last = mapOf("due" to 7 * day, "notDue" to 1 * day, "old" to 2 * day, "fresh" to 9 * day)
        val picked = TrainModePassages.pick(mode(sessionLength = 2), listOf(fresh, old, notDue, due), last, now, false, kotlin.random.Random(0))
        assertEquals(setOf("due", "notDue"), picked.map { it.id }.toSet())
        val three = TrainModePassages.pick(mode(sessionLength = 3), listOf(fresh, old, notDue, due), last, now, false, kotlin.random.Random(0))
        assertEquals(setOf("due", "notDue", "old"), three.map { it.id }.toSet())
    }

    @Test
    fun theOtherOrdersTakeTheFirstPassagesOfTheirOrder() {
        val genesis = dated("genesis", created = 1L, address = Address(0, 1, 1), level = PassageLevel.ONE)
        val john = dated("john", created = 3L, address = Address(42, 3, 16), level = PassageLevel.THREE)
        val jude = dated("jude", created = 2L, address = Address(64, 1, 1), level = PassageLevel.TWO)
        val all = listOf(john, jude, genesis)
        fun first(order: PassageOrder) =
            TrainModePassages.pick(mode(sessionLength = 1).copy(order = order), all, emptyMap(), 0L, false, kotlin.random.Random(0)).single().id
        assertEquals("genesis", first(PassageOrder.ADDRESS))
        assertEquals("john", first(PassageOrder.RECENTLY_CREATED))
        assertEquals("john", first(PassageOrder.LEVEL))
        assertEquals("john", first(PassageOrder.MAX_LEVEL))
    }

    @Test
    fun pickTakesOnlyWhatTheModeTakesAndNothingWhenItIsOff() {
        val kept = passage("kept", tags = listOf("a"))
        val left = passage("left")
        val picked = TrainModePassages.pick(mode(include = listOf("a")), listOf(kept, left), emptyMap(), 0L, false, kotlin.random.Random(0))
        assertEquals(listOf("kept"), picked.map { it.id })
        assertTrue(TrainModePassages.pick(mode(enabled = false), listOf(kept, left), emptyMap(), 0L, false, kotlin.random.Random(0)).isEmpty())
    }

    @Test
    fun aPassageThatSlippedLatelyComesBeforeOneThatWaitedLongerWithNoSlip() {
        val now = 10 * day
        val clean = dated("clean")
        val slipped = dated("slipped")
        val last = mapOf("clean" to 2 * day, "slipped" to 5 * day)
        fun first(slips: Map<String, Int>) =
            TrainModePassages.pick(mode(sessionLength = 1), listOf(clean, slipped), last, now, false, kotlin.random.Random(0), slips).single().id
        assertEquals("clean", first(emptyMap()))
        assertEquals("slipped", first(mapOf("slipped" to 1)))
        assertEquals("the due come first, slips or not", "due", TrainModePassages.pick(
            mode(sessionLength = 1), listOf(dated("due", every = 1), slipped), last + ("due" to 8 * day), now, false, kotlin.random.Random(0), mapOf("slipped" to 5),
        ).single().id)
    }

    @Test
    fun overManySessionsPassagesComeAsOftenAsTheySlip() {
        val passages = (0 until 30).map { dated("p$it") }
        val slips = mapOf("p0" to 2, "p1" to 1)
        val last = HashMap<String, Long>()
        val times = HashMap<String, Int>()
        val random = kotlin.random.Random(5)
        for (session in 1..600) {
            val now = session * day
            // Each test of a session a minute after the one before, in the order asked.
            TrainModePassages.pick(mode(sessionLength = 3), passages, last, now, false, random, slips).forEachIndexed { i, passage ->
                last[passage.id] = now + i * 60_000L
                times.merge(passage.id, 1, Int::plus)
            }
        }
        val clean = (2 until 30).map { times.getValue("p$it") }
        assertTrue("the clean ones take turns evenly: $clean", clean.max() - clean.min() <= 5)
        val each = clean.average()
        assertEquals("two slips: about three times as often", 3.0, times.getValue("p0") / each, 0.5)
        assertEquals("one slip: about twice as often", 2.0, times.getValue("p1") / each, 0.3)
    }

    @Test
    fun slipsShortenTheWaitAndNeverTrainedWaitsLongest() {
        assertEquals(10L, Slipping.waited(lastTrainedAt = 90L, slips = 0, now = 100L))
        assertEquals(30L, Slipping.waited(lastTrainedAt = 90L, slips = 2, now = 100L))
        assertEquals("slips beyond the tests counted count as all of them", 60L, Slipping.waited(90L, 99, 100L))
        assertEquals("a clock set back waits nothing", 0L, Slipping.waited(120L, 3, 100L))
        assertEquals(Long.MAX_VALUE, Slipping.waited(null, 0, 100L))
    }
}
