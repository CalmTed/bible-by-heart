package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TrainMode
import com.calmted.biblebyheart.training.GeneratorFixtures.passage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class TrainingPlanTest {
    private val john = passage("john", Address(42, 3, 16))
    private val romans = passage("romans", Address(44, 5, 8))

    private fun tests(
        passages: List<Passage>,
        archiveTagIds: Set<String> = emptySet(),
        textOf: (Passage) -> String = { it.text },
        seed: Int = 0,
    ) = TrainingPlan.session(passages, archiveTagIds, { emptyList() }, textOf, { BookNameLanguage.ENGLISH }, Random(seed), TrainingPlan.EVERY_PASSAGE).tests

    @Test
    fun asksEveryPassageOnceAtLevelOne() {
        val asked = tests(listOf(john, romans))
        assertEquals(setOf("john", "romans"), asked.map { it.planned.passageId }.toSet())
        assertEquals(2, asked.size)
        assertTrue(asked.all { it.planned.level == TestLevel.L10 || it.planned.level == TestLevel.L11 })
    }

    @Test
    fun asksAPassageAtLevelTwoByPlacingItsText() {
        val asked = tests(listOf(passage("john", Address(42, 3, 16), maxLevel = PassageLevel.TWO))).single()
        assertEquals(TestLevel.L20, asked.planned.level)
        assertEquals(Address(42, 3, 16), asked.place?.address)
        assertEquals("Text of john. It has two sentences.", asked.prompt)
    }

    @Test
    fun asksAPassageAtLevelFiveByTypingItAndCheckingIt() {
        val asked = tests(listOf(passage("john", Address(42, 3, 16), maxLevel = PassageLevel.FIVE))).single()
        assertEquals(TestLevel.L50, asked.planned.level)
        assertTrue(asked.typing?.checked == true)
        assertTrue(asked.typing?.row("Te").orEmpty().isEmpty())
    }

    @Test
    fun asksAPassageAtLevelFourByTypingIt() {
        val asked = tests(listOf(passage("john", Address(42, 3, 16), maxLevel = PassageLevel.FOUR))).single()
        assertEquals(TestLevel.L40, asked.planned.level)
        assertTrue(asked.typing?.text in listOf("Text of john. It has two sentences.", "Text of john.", "It has two sentences."))
        assertEquals("John 3:16", asked.prompt)
    }

    @Test
    fun asksAPassageAtLevelThreeByPuttingWordsBackThenPlacingIt() {
        val asked = tests(listOf(passage("john", Address(42, 3, 16), maxLevel = PassageLevel.THREE))).single()
        assertEquals(TestLevel.L30, asked.planned.level)
        assertEquals("Text of john. It has two sentences.", asked.prompt)
        assertEquals(listOf("Text", "of", "john.", "It", "has", "two", "sentences."), asked.gaps?.words)
        assertEquals(asked.planned.question.missingWords, asked.gaps?.missing)
        assertEquals(Address(42, 3, 16), asked.place?.address)
    }

    @Test
    fun asksBothKindsOfLevelTwoWhenTheLibraryOffersEnoughText() {
        val library = (1..5).map { passage("p$it", Address(0, 1, it), maxLevel = PassageLevel.TWO) }
        val asked = GeneratorFixtures.seeds.take(20).flatMap { seed -> tests(library, seed = seed) }
        assertEquals(setOf(TestLevel.L20, TestLevel.L21), asked.map { it.planned.level }.toSet())
        for (test in asked.filter { it.planned.level == TestLevel.L21 }) {
            assertEquals(library.map { it.id }.toSet(), test.firstWords?.passages?.map { it.passageId }?.toSet())
            assertEquals("Text of ${test.planned.passageId}. It has two sentences.", test.rightOption)
        }
    }

    @Test
    fun asksBothKindsOfLevelOneWhenTheLibraryOffersEnoughText() {
        val library = (1..5).map { passage("p$it", Address(0, 1, it)) }
        val levels = GeneratorFixtures.seeds.take(20).flatMap { seed -> tests(library, seed = seed).map { it.planned.level } }.toSet()
        assertEquals(setOf(TestLevel.L10, TestLevel.L11), levels)
    }

    @Test
    fun choosingTextNeverOffersAPassageWithoutText() {
        val library = (1..4).map { passage("p$it", Address(0, 1, it)) } + passage("textless", Address(0, 1, 9), text = "")
        for (seed in GeneratorFixtures.seeds.take(50)) {
            for (asked in tests(library, seed = seed).filter { it.planned.level == TestLevel.L11 }) {
                assertTrue("textless" !in asked.planned.question.passageOptionIds)
                assertTrue(asked.options.all { it.isNotEmpty() })
            }
        }
    }

    @Test
    fun eachTestCarriesItsPassageStandingFromTheHistory() {
        val history = listOf(GeneratorFixtures.entry("john", 1), GeneratorFixtures.entry("john", 2), GeneratorFixtures.entry("romans", 3, errorCount = 1))
        val asked = TrainingPlan.session(listOf(john, romans), emptySet(), { history }, { it.text }, { BookNameLanguage.ENGLISH }, Random(0), TrainingPlan.EVERY_PASSAGE).tests
        val standings = asked.associate { it.planned.passageId to it.standing }
        assertEquals(LevelStanding(john, perfectRun = 2), standings["john"])
        assertEquals(LevelStanding(romans, perfectRun = 0), standings["romans"])
    }

    @Test
    fun leavesOutArchivedDeletedAndTextlessPassages() {
        val archived = passage("archived", Address(0, 1, 1)).copy(tagIds = listOf("archive"))
        val deleted = passage("deleted", Address(0, 1, 2), deleted = true)
        val textless = passage("textless", Address(0, 1, 3), text = "")
        val asked = tests(listOf(john, archived, deleted, textless), archiveTagIds = setOf("archive"))
        assertEquals(listOf("john"), asked.map { it.planned.passageId })
    }

    @Test
    fun takesTextFromWhereItIsKept() {
        val esv = passage("esv", Address(42, 3, 16), text = "")
        val asked = tests(listOf(esv), textOf = { "For God so loved the world." })
        assertEquals("For God so loved the world.", asked.single().prompt)
    }

    @Test
    fun takesAtMostOneSessionLength() {
        val many = (1..TrainMode.DEFAULT_SESSION_LENGTH + 5).map { passage("p$it", Address(0, 1, it)) }
        assertEquals(TrainMode.DEFAULT_SESSION_LENGTH, tests(many).size)
    }

    @Test
    fun orderIsLeftToChance() {
        val many = (1..8).map { passage("p$it", Address(0, 1, it)) }
        val orders = GeneratorFixtures.seeds.take(20).map { seed -> tests(many, seed = seed).map { it.planned.passageId } }.toSet()
        assertTrue(orders.size > 1)
    }

    @Test
    fun asksATestAgainAtAnotherLevelForTheSamePassageAndStanding() {
        val library = (1..5).map { passage("p$it", Address(0, 1, it), maxLevel = PassageLevel.TWO) }
        val session = TrainingPlan.session(library, emptySet(), { emptyList() }, { it.text }, { BookNameLanguage.ENGLISH }, Random(0), TrainingPlan.EVERY_PASSAGE)
        val test = session.tests.first()
        val lower = session.again(test, PassageLevel.ONE)
        assertEquals(test.planned.passageId, lower.planned.passageId)
        assertEquals(PassageLevel.ONE, lower.level)
        assertEquals(test.standing, lower.standing)
        assertEquals(PassageLevel.TWO, session.again(lower, PassageLevel.TWO).level)
    }

    @Test
    fun aTestCanBeAskedAgainAtTheTopLevel() {
        val session = TrainingPlan.session(listOf(john, romans), emptySet(), { emptyList() }, { it.text }, { BookNameLanguage.ENGLISH }, Random(0), TrainingPlan.EVERY_PASSAGE)
        assertEquals(PassageLevel.FIVE, session.again(session.tests.first(), PassageLevel.FIVE).level)
    }

    @Test
    fun aModeTestingAtALevelAsksEveryPassageThere() {
        val atThree = TrainingPlan.EVERY_PASSAGE.copy(testAsLevel = PassageLevel.THREE)
        val asked = TrainingPlan.session(listOf(john, romans), emptySet(), { emptyList() }, { it.text }, { BookNameLanguage.ENGLISH }, Random(0), atThree, developerMode = true).tests
        assertEquals(listOf(PassageLevel.THREE, PassageLevel.THREE), asked.map { it.level })
    }

    @Test
    fun levelThreeAsksItsInOrderKindOnlyInDeveloperMode() {
        val atThree = passage("john", Address(42, 3, 16), maxLevel = PassageLevel.THREE)
        fun levels(developerMode: Boolean) = (0 until 40).map { seed ->
            TrainingPlan.session(listOf(atThree), emptySet(), { emptyList() }, { it.text }, { BookNameLanguage.ENGLISH }, Random(seed), TrainingPlan.EVERY_PASSAGE, developerMode = developerMode)
                .tests.single().planned.level
        }.toSet()
        assertEquals(setOf(TestLevel.L30), levels(developerMode = false))
        assertEquals(setOf(TestLevel.L30, TestLevel.L32), levels(developerMode = true))
        val chosen = (0 until 40).flatMap { seed ->
            TrainingPlan.these(listOf("john"), listOf(atThree), { emptyList() }, { it.text }, { BookNameLanguage.ENGLISH }, Random(seed)).tests.map { it.planned.level }
        }.toSet()
        assertEquals(setOf(TestLevel.L30), chosen)
    }

    @Test
    fun asksLevelThreeInOrderByPuttingEveryPhraseBackThenPlacingIt() {
        val atThree = passage("john", Address(42, 3, 16), maxLevel = PassageLevel.THREE)
        val asked = (0 until 40).asSequence().map { seed ->
            TrainingPlan.session(listOf(atThree), emptySet(), { emptyList() }, { it.text }, { BookNameLanguage.ENGLISH }, Random(seed), TrainingPlan.EVERY_PASSAGE, developerMode = true)
                .tests.single()
        }.first { it.planned.level == TestLevel.L32 }
        val gaps = requireNotNull(asked.gaps)
        assertTrue(asked.inOrder)
        assertEquals(listOf("Text of john.", "It has", "two sentences."), gaps.order.map(gaps::text))
        assertEquals((0..6).toList(), gaps.words.indices.filter { gaps.gapOf(it) != null })
        assertEquals(Address(42, 3, 16), asked.place?.address)
    }

    @Test
    fun aModeTakesOnlyThePassagesItsFiltersLetThrough() {
        val tagged = john.copy(tagIds = listOf("psalms"))
        val mode = TrainingPlan.EVERY_PASSAGE.copy(includeTagIds = listOf("psalms"))
        val asked = TrainingPlan.session(listOf(tagged, romans), emptySet(), { emptyList() }, { it.text }, { BookNameLanguage.ENGLISH }, Random(0), mode).tests
        assertEquals(listOf("john"), asked.map { it.planned.passageId })
    }

    @Test
    fun aSessionOfOnePassageAsksItSeveralTimesArchivedOrNot() {
        val archived = john.copy(tagIds = listOf("archive"))
        val session = TrainingPlan.these(listOf("john"), listOf(archived, romans), { emptyList() }, { it.text }, { BookNameLanguage.ENGLISH }, Random(0))
        assertEquals(List(TrainingPlan.FEWEST_CHOSEN_TESTS) { "john" }, session.tests.map { it.planned.passageId })
    }

    @Test
    fun aSessionOfChosenPassagesAsksThemInRoundsUntilEnoughAreAsked() {
        val psalm = passage("psalm", Address(18, 23, 1))
        fun asked(vararg ids: String) = TrainingPlan.these(
            ids.toList(), listOf(john, romans, psalm), { emptyList() }, { it.text }, { BookNameLanguage.ENGLISH }, Random(0),
        ).tests.map { it.planned.passageId }
        assertEquals(listOf("romans", "john", "romans", "john"), asked("romans", "john"))
        val typed = listOf(john, romans, psalm).map { it.copy(level = PassageLevel.FOUR, maxLevel = PassageLevel.FOUR) }
        val asked = TrainingPlan.these(
            listOf("psalm", "john", "romans"), typed, { emptyList() }, { it.text }, { BookNameLanguage.ENGLISH }, Random(0),
        ).tests.map { it.planned.passageId }
        assertEquals(listOf("psalm", "john", "romans"), asked)
        assertEquals(listOf("john", "john", "john"), asked("gone", "john", "john"))
    }

    @Test
    fun repeatingPassagesAsksEachOneInBothKinds() {
        for ((level, kinds) in listOf(PassageLevel.ONE to setOf(TestLevel.L10, TestLevel.L11), PassageLevel.TWO to setOf(TestLevel.L20, TestLevel.L21))) {
            val library = (1..6).map { passage("p$it", Address(0, 1, it), maxLevel = level) }
            for (seed in GeneratorFixtures.seeds.take(20)) for (count in 1..4) {
                val asked = TrainingPlan.these(
                    library.take(count).map { it.id }, library, { emptyList() }, { it.text }, { BookNameLanguage.ENGLISH }, Random(seed),
                ).tests.groupBy({ it.planned.passageId }) { it.planned.level }
                assertEquals(List(count) { kinds }, asked.values.map { it.toSet() })
            }
        }
    }

    @Test
    fun aSessionAsksTheTwoKindsEvenlyAndNeverThreeOfOneInARow() {
        val library = (1..10).map { passage("p$it", Address(0, 1, it)) }
        for (seed in GeneratorFixtures.seeds.take(20)) {
            val levels = tests(library, seed = seed).map { it.planned.level }
            assertEquals(levels.size / 2, levels.count { it == TestLevel.L10 })
            assertTrue(levels.windowed(3).none { it.toSet().size == 1 })
        }
    }

    @Test
    fun aSessionOfAPassageGoneOrWithoutTextAsksNothing() {
        val textless = passage("textless", Address(0, 1, 3), text = "")
        assertTrue(TrainingPlan.these(listOf("gone"), listOf(john), { emptyList() }, { it.text }, { BookNameLanguage.ENGLISH }, Random(0)).tests.isEmpty())
        assertTrue(TrainingPlan.these(listOf("textless"), listOf(textless), { emptyList() }, { it.text }, { BookNameLanguage.ENGLISH }, Random(0)).tests.isEmpty())
    }

    @Test
    fun aSteppedBackPassageIsAskedAtItsNewLevelWithNoRun() {
        val atThree = passage("john", Address(42, 3, 16), maxLevel = PassageLevel.THREE)
        val session = TrainingPlan.session(listOf(atThree, romans), emptySet(), { emptyList() }, { it.text }, { BookNameLanguage.ENGLISH }, Random(0), TrainingPlan.EVERY_PASSAGE)
        val back = session.steppedBack(SessionLevels.stepBack(atThree, PassageLevel.TWO))
        assertEquals(PassageLevel.TWO, back.level)
        assertEquals(PassageLevel.TWO, back.standing.reached)
        assertEquals(0, back.standing.perfectRun)
    }
}
