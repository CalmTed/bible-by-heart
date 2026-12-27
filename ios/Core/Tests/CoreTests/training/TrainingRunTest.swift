import Core
import XCTest

/// The option an answer picked, when it picked one.
private func optionIndex(_ answer: Answer) -> Int? {
    if case .option(let index) = answer { return index }
    return nil
}

final class TrainingRunTest: XCTestCase {
    private typealias F = GeneratorFixtures

    private func asked(_ id: String, right: Int = 1) throws -> AskedTest {
        AskedTest(
            planned: PlannedTest(passageId: id, level: .l10, question: TestQuestion()), prompt: "text of \(id)",
            options: ["A", "B", "C", "D"],
            right: right, standing: LevelStanding(passage: try F.passage(id, try addr(43, 3, 16)), perfectRun: 0),
            whole: WholeText.of("text of \(id)", nil)
        )
    }

    private func twoTests() throws -> TrainingRun { TrainingRun([try asked("first"), try asked("second")]) }
    private func four() throws -> TrainingRun { TrainingRun([try asked("a"), try asked("b"), try asked("c"), try asked("d")]) }
    private func second() throws -> TrainingRun { try twoTests().pick(1).next() }

    private func ids(_ run: TrainingRun) -> [String] { run.tests.map(\.planned.passageId) }

    func testATestIsDoneOnceItIsAnsweredRightAndStaysSo() throws {
        let run = try twoTests()
        XCTAssertFalse(run.isDone(0))
        XCTAssertFalse(run.pick(0).isDone(0))
        let right = run.pick(1)
        XCTAssertTrue(right.isDone(0))
        XCTAssertFalse(right.isDone(1))
        let next = right.next()
        XCTAssertTrue(next.isDone(0))
        XCTAssertTrue(next.lookAt(0).isDone(0))
        XCTAssertFalse(next.lookAt(0).isDone(1))
    }

    func testARightPickMovesOnToTheNextTest() throws {
        let picked = try twoTests().pick(1)
        XCTAssertTrue(picked.pickedRight)
        let next = picked.next()
        XCTAssertEqual("second", next.test?.planned.passageId)
        XCTAssertNil(next.picked)
    }

    func testAWrongPickAsksTheNextTestAndTheMissedOneTwoTestsLater() throws {
        let picked = try four().pick(0)
        XCTAssertTrue(picked.pickedWrong)
        XCTAssertFalse(picked.pickedRight)
        let next = picked.next()
        XCTAssertEqual(0, next.current)
        XCTAssertEqual("b", next.test?.planned.passageId)
        XCTAssertNil(next.picked)
        XCTAssertEqual(0, next.missed)
        XCTAssertEqual(["b", "c", "a", "d"], ids(next))
    }

    func testAMissedTestWithOneTestLeftAfterItGoesToTheEnd() throws {
        XCTAssertEqual(["second", "first"], ids(try twoTests().pick(0).next()))
    }

    func testTheLastTestLeftIsAskedAgainAtOnce() throws {
        let again = try second().pick(0).next()
        XCTAssertEqual(1, again.current)
        XCTAssertEqual("second", again.test?.planned.passageId)
        XCTAssertNil(again.picked)
        XCTAssertEqual(1, again.missed)
        XCTAssertTrue(again.waiting.isEmpty)
    }

    func testAMissedTestComesBackWithItsMissesTriesAndTime() throws {
        let tries = [TestTry(startedAt: 10, finishedAt: 20)]
        let moved = try four().pick(0).next(tries: tries, spent: 3_000)
        let back = moved.pick(1).next().pick(1).next()
        let test = try XCTUnwrap(back.test)
        XCTAssertEqual("a", test.planned.passageId)
        XCTAssertEqual(["A"], back.wrongs.compactMap(optionIndex).map { test.options[$0] })
        XCTAssertEqual(tries, back.waiting[back.current]?.tries)
        XCTAssertEqual(3_000, back.waiting[back.current]?.spent)
        let secondWrong = test.options.firstIndex(of: "C") ?? -1
        let againLater = back.pick(secondWrong).next(tries: tries + [TestTry(startedAt: 30, finishedAt: 40)], spent: 5_000)
        XCTAssertEqual(["b", "c", "d", "a"], ids(againLater))
        let waitingA = againLater.tests[3]
        XCTAssertEqual(["A", "C"], againLater.waiting[3]?.wrongs.compactMap(optionIndex).map { waitingA.options[$0] })
        XCTAssertEqual(2, againLater.waiting[3]?.tries.count)
        let done = back.pick(test.right).next()
        XCTAssertEqual("d", done.test?.planned.passageId)
        XCTAssertEqual(0, done.missed)
        XCTAssertTrue(done.waiting.isEmpty)
    }

    func testAMissedTestComesBackWithItsOptionsInANewOrderAndTheRightOneElsewhere() throws {
        for seed in 0..<50 {
            let moved = try four().pick(0).next(random: SeededRandom(seed: Int32(seed)))
            let a = moved.tests[2]
            XCTAssertEqual("B", a.rightOption)
            XCTAssertNotEqual(1, a.right)
            XCTAssertEqual(["A", "B", "C", "D"], Set(a.options))
            let wrongs = moved.waiting[2]?.wrongs ?? []
            XCTAssertEqual(1, wrongs.count)
            XCTAssertEqual(["A"], wrongs.compactMap(optionIndex).map { a.options[$0] })
        }
    }

    func testTheLastTestAskedAgainHasItsOptionsInANewOrder() throws {
        let second = try second()
        let wrong = second.test?.right == 0 ? 1 : 0
        let again = second.pick(wrong).next(random: SeededRandom(seed: Int32(3)))
        let test = try XCTUnwrap(again.test)
        XCTAssertEqual("B", test.rightOption)
        XCTAssertNotEqual(1, test.right)
        XCTAssertNotEqual(["A", "B", "C", "D"], test.options)
        XCTAssertEqual(1, again.missed)
        XCTAssertEqual(1, again.wrongs.count)
        XCTAssertFalse(again.wrongs.contains { test.isRight($0) })
    }

    func testAReorderedTestPlansItsQuestionInTheSameOrder() throws {
        let addresses = [try addr(43, 3, 16), try addr(1, 1, 1), try addr(19, 23, 1)]
        let test = AskedTest(
            planned: PlannedTest(passageId: "a", level: .l10, question: TestQuestion(addressOptions: addresses)), prompt: "",
            options: ["J", "G", "P"], right: 0, standing: LevelStanding(passage: try F.passage("a", addresses[0]), perfectRun: 0),
            whole: WholeText.of("", nil)
        )
        let reordered = test.reordered([2, 0, 1])
        XCTAssertEqual(["P", "J", "G"], reordered.options)
        XCTAssertEqual(1, reordered.right)
        XCTAssertEqual([addresses[2], addresses[0], addresses[1]], reordered.planned.question.addressOptions)
    }

    func testANewOrderIsNeverTheOldOne() throws {
        let test = try asked("a")
        for seed in 0..<100 {
            let order = TrainingRun.newOrder(test, SeededRandom(seed: Int32(seed)))
            XCTAssertNotEqual([0, 1, 2, 3], order)
            XCTAssertNotEqual(test.right, order.firstIndex(of: test.right))
        }
    }

    func testATestWaitingFurtherOnMovesUpWhenAnotherIsMovedPastIt() throws {
        let five = TrainingRun([try asked("a"), try asked("b"), try asked("c"), try asked("d"), try asked("e")])
        let twice = five.pick(0).next().pick(0).next()
        XCTAssertEqual(["c", "a", "b", "d", "e"], ids(twice))
        XCTAssertEqual([1, 2], Set(twice.waiting.keys))
        let a = twice.pick(1).next()
        XCTAssertEqual("a", a.test?.planned.passageId)
        XCTAssertEqual(1, a.missed)
    }

    func testAReplacedTestNoLongerWaits() throws {
        let back = try four().pick(0).next().pick(1).next().pick(1).next()
        let replaced = back.replace(try asked("a"))
        XCTAssertEqual(0, replaced.missed)
        XCTAssertNil(replaced.waiting[replaced.current])
    }

    func testAnAnsweredTestKeepsItsAnswer() throws {
        XCTAssertEqual(.option(0), try twoTests().pick(0).pick(1).picked)
    }

    func testWithoutAPickNextChangesNothing() throws {
        let run = try twoTests()
        XCTAssertEqual(run, run.next())
    }

    func testAnOptionThatIsNotThereIsNotPicked() throws {
        XCTAssertNil(try twoTests().pick(4).picked)
        XCTAssertNil(try twoTests().pick(-1).picked)
    }

    func testFinishesAfterTheLastRightPick() throws {
        let done = try twoTests().pick(1).next().pick(1).next()
        XCTAssertTrue(done.finished)
        XCTAssertNil(done.test)
        XCTAssertEqual(done, done.pick(1))
    }

    func testASessionWithNoTestsIsFinishedAtOnce() {
        XCTAssertTrue(TrainingRun([]).finished)
    }

    func testLooksBackAtADoneTestAndComesBack() throws {
        let looking = try second().lookAt(0)
        XCTAssertEqual(0, looking.looking)
        XCTAssertEqual(0, looking.shown)
        XCTAssertEqual("second", looking.test?.planned.passageId)
        let back = looking.lookAt(1)
        XCTAssertNil(back.looking)
        XCTAssertEqual(1, back.shown)
    }

    func testOnlyDoneTestsCanBeLookedBackAt() throws {
        let run = try twoTests()
        let second = try second()
        XCTAssertEqual(run, run.lookAt(0))
        XCTAssertEqual(second, second.lookAt(1))
        XCTAssertEqual(second, second.lookAt(2))
        XCTAssertEqual(second, second.lookAt(-1))
    }

    func testNothingIsPickedOrAdvancedWhileLookingBack() throws {
        let looking = try second().lookAt(0)
        XCTAssertEqual(looking, looking.pick(1))
        let wrong = try second().pick(0).lookAt(0)
        XCTAssertEqual(wrong, wrong.next())
        XCTAssertEqual(.option(0), wrong.lookAt(1).picked)
    }

    private func john316() throws -> Address { try addr(42, 3, 16) }

    private func placeRun(_ id: String = "john", _ level: TestLevel = .l20) throws -> TrainingRun {
        let passage = try F.passage(id, try john316())
        return TrainingRun([
            AskedTest.placeOf(
                PlannedTest(passageId: id, level: level, question: TestQuestion()), passage, "For God so loved the world.", .english,
                LevelStanding(passage: passage, perfectRun: 0)
            )
        ])
    }

    func testTheRightAddressMovesOnAndAWrongOneAsksAgain() throws {
        let place = try placeRun()
        XCTAssertTrue(place.pick(.at(try john316())).pickedRight)
        XCTAssertTrue(place.pick(.at(try john316())).next().finished)
        let wrong = place.pick(.at(try addr(42, 3, 17)))
        XCTAssertTrue(wrong.pickedWrong)
        XCTAssertEqual(.at(try addr(42, 3, 17)), wrong.picked)
        XCTAssertEqual(0, wrong.next().current)
        XCTAssertNil(wrong.next().picked)
    }

    func testATestAnsweredByAnAddressTakesNoOptionAndTheOtherWayRound() throws {
        let place = try placeRun()
        let run = try twoTests()
        XCTAssertEqual(place, place.pick(0))
        XCTAssertEqual(run, run.pick(.at(try john316())))
    }

    private func partAsked(_ id: String) throws -> AskedTest {
        AskedTest(
            planned: PlannedTest(passageId: id, level: .l10, question: TestQuestion()), prompt: "text of \(id)",
            options: ["A", "B", "C", "D"],
            right: 1, standing: LevelStanding(passage: try F.passage(id, try addr(43, 3, 16)), perfectRun: 0),
            whole: WholeText(before: "One is here.", asked: "Two follows.", after: "")
        )
    }

    func testARightAnswerToAPartWaitsForContinueAndOneToTheWholeTextMovesOn() throws {
        let part = TrainingRun([try partAsked("a"), try asked("b")])
        XCTAssertFalse(part.waits)
        let missed = part.pick(0)
        XCTAssertFalse(missed.waits || missed.movesOn)
        let waiting = part.pick(1)
        XCTAssertTrue(waiting.waits)
        XCTAssertFalse(waiting.movesOn)
        let next = waiting.next()
        XCTAssertEqual(1, next.current)
        let whole = next.pick(1)
        XCTAssertTrue(whole.movesOn)
        XCTAssertFalse(whole.waits)
    }

    func testLeavingWhileAPartWaitsCountsItsPassageAsTrained() throws {
        let run = TrainingRun([try asked("a"), try partAsked("b"), try asked("c")])
        XCTAssertEqual([], run.trained)
        let second = run.pick(1).next()
        XCTAssertEqual(["a"], second.trained)
        XCTAssertEqual(["a"], second.pick(0).trained)
        XCTAssertEqual(["a", "b"], second.pick(1).trained)
    }

    func testWhileAPartWaitsTheTestsBeforeItCanBeLookedBackAt() throws {
        let waiting = TrainingRun([try asked("a"), try partAsked("b")]).pick(1).next().pick(1)
        let looking = waiting.lookAt(0)
        XCTAssertEqual(0, looking.shown)
        XCTAssertEqual(looking, looking.next())
        XCTAssertEqual(waiting, looking.lookAt(1))
    }

    func testARightAnswerOnItsWayIsNotInterruptedByLookingBack() throws {
        let right = try second().pick(1)
        XCTAssertEqual(right, right.lookAt(0))
    }

    private func level(_ id: String, _ level: PassageLevel) throws -> TrainingRun {
        try placeRun(id, level == .one ? .l10 : .l20)
    }

    private func miss(_ run: TrainingRun, _ times: Int) throws -> TrainingRun {
        var missed = run
        for i in 1...times { missed = (i == 1 ? missed : missed.next()).pick(.at(try addr(42, 3, 17))) }
        return missed
    }

    func testTheThirdMissOffersTheLevelBelow() throws {
        let atTwo = try level("john", .two)
        XCTAssertNil(try miss(atTwo, 2).stepBack(0))
        XCTAssertEqual(2, try miss(atTwo, 2).missed)
        XCTAssertEqual(.one, try miss(atTwo, 3).stepBack(0))
        XCTAssertEqual(.one, try miss(atTwo, 4).stepBack(0))
        XCTAssertNil(try miss(atTwo, 3).next().stepBack(0))
    }

    func testTheLevelBelowIsNeverAboveTheLevelEarned() throws {
        XCTAssertEqual(.one, try placeRun("john", .l40).stepBack(5 * 60_000))
    }

    func testTimeOffersNoLevelBelowBeforeLevelFour() throws {
        XCTAssertNil(try level("john", .two).stepBack(60 * 60_000))
    }

    func testTheFirstLevelOffersNoLevelBelow() throws {
        XCTAssertNil(try miss(try level("john", .one), 3).stepBack(0))
    }

    func testARightAnswerStartsTheNextTestWithNoMisses() throws {
        let back = try four().pick(0).next().pick(1).next().pick(1).next()
        let missed = back.pick(back.test?.right ?? -1)
        XCTAssertEqual(1, missed.missed)
        XCTAssertEqual(0, missed.next().missed)
    }

    func testAnotherTestTakesThePlaceOfTheOneAskedUnansweredAndNotMissed() throws {
        let missed = try miss(try level("john", .two), 3)
        let other = try asked("john")
        let replaced = missed.replace(other)
        XCTAssertEqual(other, replaced.test)
        XCTAssertNil(replaced.picked)
        XCTAssertEqual(0, replaced.missed)
        XCTAssertEqual(0, replaced.current)
        XCTAssertTrue(replaced.pick(1).pickedRight)
    }

    func testARightAnswerOnItsWayOrALookBackIsNotReplaced() throws {
        let right = try twoTests().pick(1)
        XCTAssertEqual(right, right.replace(try asked("other")))
        let looking = try second().lookAt(0)
        XCTAssertEqual(looking, looking.replace(try asked("other")))
    }
}

final class TrainingRunGapsTest: XCTestCase {
    private func john316() throws -> Address { try addr(42, 3, 16) }

    // Missing: "For" (0), "so" (2) and "the" (4), banked alphabetically.
    private func johnGaps() throws -> TrainingRun {
        let john = try GeneratorFixtures.passage("john", try john316(), text: "For God so loved the world.")
        return TrainingRun([
            AskedTest.gapsOf(
                PlannedTest(passageId: "john", level: .l30, question: TestQuestion(missingWords: [0, 2, 4])), john, john.text, .english,
                LevelStanding(passage: john, perfectRun: 0)
            )
        ])
    }

    private func filled() throws -> TrainingRun {
        try johnGaps().pick(.word(gap: 0, word: 0)).pick(.word(gap: 1, word: 2)).pick(.word(gap: 2, word: 4))
    }

    func testRightWordsFillTheGapsInTheirOrderThenTheAddressIsAsked() throws {
        let run = try johnGaps()
        XCTAssertTrue(run.filling)
        let first = run.pick(.word(gap: 0, word: 0))
        XCTAssertEqual([0], first.putBack)
        XCTAssertNil(first.picked)
        let second = first.pick(.word(gap: 1, word: 2)).pick(.word(gap: 2, word: 4))
        XCTAssertFalse(second.filling)
        XCTAssertTrue(second.pick(.at(try john316())).pickedRight)
        XCTAssertTrue(second.pick(.at(try john316())).next().finished)
    }

    func testAMissedWordBringsTheBankBackInANewOrderWithTheWordsPutBack() throws {
        let missed = try johnGaps().pick(.word(gap: 0, word: 0)).pick(.word(gap: 1, word: 4)).next(random: SeededRandom(seed: Int32(5)))
        XCTAssertEqual([0], missed.putBack)
        let test = missed.test
        XCTAssertNotEqual([0, 2, 4], test?.gaps?.missing)
        XCTAssertEqual([0, 2, 4], Set(test?.gaps?.missing ?? []))
        XCTAssertEqual(test?.gaps?.missing, test?.planned.question.missingWords)
        XCTAssertTrue(missed.pick(.word(gap: 1, word: 2)).pick(.word(gap: 2, word: 4)).pick(.at(try john316())).pickedRight)
    }

    func testTheAddressIsNotTakenWhileGapsAreLeftNorAWordAfter() throws {
        let run = try johnGaps()
        XCTAssertEqual(run, run.pick(.at(try john316())))
        let filled = try filled()
        XCTAssertEqual(filled, filled.pick(.word(gap: 2, word: 4)))
    }

    func testAWordForAnotherGapOrUsedAlreadyIsNotTaken() throws {
        let run = try johnGaps()
        XCTAssertEqual(run, run.pick(.word(gap: 1, word: 2)))
        let first = run.pick(.word(gap: 0, word: 0))
        XCTAssertEqual(first, first.pick(.word(gap: 1, word: 0)))
        XCTAssertEqual(run, run.pick(.word(gap: 0, word: 1)))
    }

    func testAWrongWordIsMissedAndTheWordsPutBackStay() throws {
        let run = try johnGaps()
        let wrong = run.pick(.word(gap: 0, word: 2))
        XCTAssertTrue(wrong.pickedWrong)
        XCTAssertEqual(1, wrong.missed)
        XCTAssertEqual(wrong, wrong.pick(.word(gap: 0, word: 0)))
        let later = run.pick(.word(gap: 0, word: 0)).pick(.word(gap: 1, word: 4))
        XCTAssertTrue(later.pickedWrong)
        XCTAssertEqual(.word(gap: 1, word: 4), later.picked)
        let again = later.next()
        XCTAssertNil(again.picked)
        XCTAssertEqual([0], again.putBack)
        XCTAssertTrue(again.filling)
        XCTAssertEqual([0, 2], again.pick(.word(gap: 1, word: 2)).putBack)
    }

    func testAWrongAddressKeepsEveryWordInItsGap() throws {
        let wrong = try filled().pick(.at(try addr(42, 3, 17)))
        XCTAssertTrue(wrong.pickedWrong)
        let again = wrong.next()
        XCTAssertEqual([0, 2, 4], again.putBack)
        XCTAssertFalse(again.filling)
    }

    func testTheNextTestOrAReplacedOneStartsWithEmptyGaps() throws {
        let run = try johnGaps()
        XCTAssertEqual([], try filled().pick(.at(try john316())).next().putBack)
        XCTAssertEqual([], run.pick(.word(gap: 0, word: 0)).replace(run.tests[0]).putBack)
    }

    func testATestWithNoGapsAsksTheAddressAtOnce() throws {
        var test = try johnGaps().tests[0]
        let gaps = try XCTUnwrap(test.gaps)
        test.gaps = Gaps(gaps.words, missing: [], ends: gaps.ends)
        let none = TrainingRun([test])
        XCTAssertFalse(none.filling)
        XCTAssertTrue(none.pick(.at(try john316())).pickedRight)
    }
}

final class TrainingRunTypingTest: XCTestCase {
    private let text = "For God so loved the world, that he gave his Son."

    private func john316() throws -> Address { try addr(42, 3, 16) }

    private func typed(_ level: TestLevel, showsAddress: Bool) throws -> TrainingRun {
        let john = try GeneratorFixtures.passage("john", try john316(), text: text, maxLevel: .five)
        return TrainingRun([
            AskedTest.typingOf(
                PlannedTest(passageId: "john", level: level, question: TestQuestion(showsAddress: showsAddress)), john, john.text, .english,
                LevelStanding(passage: john, perfectRun: 0)
            )
        ])
    }

    private func run(showsAddress: Bool) throws -> TrainingRun { try typed(.l40, showsAddress: showsAddress) }
    private func checked(showsAddress: Bool) throws -> TrainingRun { try typed(.l50, showsAddress: showsAddress) }

    private func checkTimes(_ run: TrainingRun, _ times: Int) -> TrainingRun {
        var checked = run
        for _ in 0..<times { checked = checked.type("For God so loved the word").check() }
        return checked
    }

    /// Keys `text` in a letter at a time, as a keyboard types it.
    private func keyLetters(_ run: TrainingRun, _ text: String) -> TrainingRun {
        var keyed = run
        for letter in text { keyed = keyed.keyIn(keyed.typedText + String(letter)) }
        return keyed
    }

    func testUnderTheAddressTheTestEndsByItselfOnTheLastRightWord() throws {
        let typing = try run(showsAddress: true)
        XCTAssertEqual("", typing.typedText)
        let almost = typing.type("For God so loved the world, that he gave his S")
        XCTAssertNil(almost.picked)
        XCTAssertTrue(almost.filling)
        let done = almost.pick(.taken(typed: "For God so loved the world, that he gave his S", word: "Son."))
        XCTAssertTrue(done.pickedRight)
        XCTAssertEqual("For God so loved the world, that he gave his Son. ", done.typedText)
        XCTAssertNil(done.next().typed)
    }

    func testTypingTheWholeTextByHandAnswersTooButALoneTypedAnswerDoesNot() throws {
        let typing = try run(showsAddress: true)
        XCTAssertEqual(typing, typing.pick(.typed("For God so loved the world that he gave his Son")))
        XCTAssertTrue(typing.type("For God so loved the world that he gave his Son").pickedRight)
    }

    func testARightWordTakenOnlyGoesIntoTheText() throws {
        let typing = try run(showsAddress: true)
        XCTAssertEqual(typing, typing.pick(.taken(typed: "For G", word: "God")))
        let taken = typing.type("For G").pick(.taken(typed: "For G", word: "God"))
        XCTAssertNil(taken.picked)
        XCTAssertEqual("For God ", taken.typedText)
        XCTAssertEqual(taken, taken.pick(.taken(typed: "For G", word: "God")))
    }

    func testAWrongWordTakenIsMissedAndContinueStartsTheTypingAgain() throws {
        let wrong = try run(showsAddress: true).type("For God so loved t").pick(.taken(typed: "For God so loved t", word: "that"))
        XCTAssertTrue(wrong.pickedWrong)
        XCTAssertEqual(1, wrong.missed)
        XCTAssertEqual(wrong, wrong.type("For God so loved the"))
        let again = wrong.next()
        XCTAssertNil(again.picked)
        XCTAssertEqual("", again.typedText)
    }

    func testFromTheFirstWordsTheAddressIsAskedOnceTheTextIsWhole() throws {
        let typing = try run(showsAddress: false)
        XCTAssertEqual("For God so loved ", typing.typedText)
        let typed = typing.type(text)
        XCTAssertNil(typed.picked)
        XCTAssertFalse(typed.filling)
        XCTAssertEqual(typed, typed.type("For"))
        XCTAssertTrue(typed.pick(.at(try john316())).pickedRight)
    }

    func testAWrongAddressKeepsTheTypedText() throws {
        let wrong = try run(showsAddress: false).type(text).pick(.at(try addr(42, 3, 17)))
        XCTAssertTrue(wrong.pickedWrong)
        XCTAssertEqual(text, wrong.next().typedText)
    }

    func testATestMissedByItsAddressComesBackWithItsTextTyped() throws {
        let typing = try run(showsAddress: false)
        var two = typing
        two.tests = typing.tests + typing.tests
        let wrong = two.type(text).pick(.at(try addr(42, 3, 17)))
        let other = wrong.next()
        XCTAssertEqual("For God so loved ", other.typedText)
        let back = other.type(text).pick(.at(try john316())).next()
        XCTAssertEqual(1, back.missed)
        XCTAssertEqual(text, back.typedText)
        XCTAssertFalse(back.filling)
    }

    func testAnAddressIsNotTakenWhileTheTextIsTyped() throws {
        let typing = try run(showsAddress: false)
        XCTAssertEqual(typing, typing.pick(.at(try john316())))
    }

    func testAReplacedTestStartsItsTypingAgain() throws {
        let typing = try run(showsAddress: true).type("For God")
        XCTAssertNil(typing.replace(typing.tests[0]).typed)
    }

    func testAtLevelFiveTheWholeTextAnswersOnlyWhenChecked() throws {
        let typed = try checked(showsAddress: true).type(text)
        XCTAssertNil(typed.picked)
        XCTAssertTrue(typed.filling)
        XCTAssertTrue(typed.check().pickedRight)
    }

    func testACheckThatMissesCutsTheTextBackWithTheNextLetterAndCountsNoMiss() throws {
        let cut = try checked(showsAddress: true).type("For God so loved the word").check()
        XCTAssertNil(cut.picked)
        XCTAssertEqual("For God so loved the worl", cut.typedText)
        XCTAssertEqual(24, cut.hint)
        XCTAssertEqual(1, cut.cuts)
        XCTAssertEqual(0, cut.missed)
    }

    func testTheHintStaysWhileTypingOnAndGoesWhenTheTextBeforeItChanges() throws {
        let cut = try checked(showsAddress: true).type("For God so loved the word").check()
        XCTAssertEqual(24, cut.type("For God so loved the world").hint)
        XCTAssertNil(cut.type("For God so loved the wor").hint)
        XCTAssertNil(cut.type("For Gad so loved the worl").hint)
    }

    func testTheMissAfterTheLastCutIsAWrongAnswerAndContinueStartsAgain() throws {
        let last = checkTimes(try checked(showsAddress: true), TestRules.checkCuts)
        XCTAssertNil(last.picked)
        let wrong = last.type("For God so loved the word").check()
        XCTAssertTrue(wrong.pickedWrong)
        XCTAssertEqual(1, wrong.missed)
        XCTAssertEqual(wrong, wrong.check())
        let again = wrong.next()
        XCTAssertEqual("", again.typedText)
        XCTAssertEqual(0, again.cuts)
        XCTAssertNil(again.hint)
        XCTAssertNil(again.type("For God so loved the word").check().picked)
    }

    func testAtLevelFiveFromTheFirstWordsARightCheckAsksTheAddressAndAWrongAddressKeepsTheText() throws {
        let typed = try checked(showsAddress: false).type(text)
        XCTAssertTrue(typed.filling)
        XCTAssertEqual(typed, typed.pick(.at(try john316())))
        let checkedText = typed.check()
        XCTAssertNil(checkedText.picked)
        XCTAssertFalse(checkedText.filling)
        let wrong = checkedText.pick(.at(try addr(42, 3, 17)))
        XCTAssertTrue(wrong.pickedWrong)
        let again = wrong.next()
        XCTAssertEqual(text, again.typedText)
        XCTAssertFalse(again.filling)
        XCTAssertTrue(again.pick(.at(try john316())).pickedRight)
    }

    func testACutOfTheWholeTextGivesNoHintLetter() throws {
        let cut = try checked(showsAddress: true).type(text + "x").check()
        XCTAssertEqual(text, cut.typedText)
        XCTAssertNil(cut.hint)
        XCTAssertTrue(cut.check().pickedRight)
    }

    func testAtLevelFiveNoWordIsTaken() throws {
        let typing = try checked(showsAddress: true).type("For G")
        XCTAssertEqual(typing, typing.pick(.taken(typed: "For G", word: "God")))
    }

    func testALevelFourTestIsNotChecked() throws {
        let typing = try run(showsAddress: true).type("For God so loved the word")
        XCTAssertEqual(typing, typing.check())
    }

    func testLettersKeyedInOneAtATimeAreTyped() throws {
        let typing = keyLetters(try run(showsAddress: true), "For God")
        XCTAssertEqual("For God", typing.typedText)
        XCTAssertFalse(typing.warned)
    }

    func testTextPutInAtOnceIsRefusedWithAWarningFirstThenMissed() throws {
        let typing = keyLetters(try run(showsAddress: true), "For G")
        let warned = typing.keyIn("For God ")
        XCTAssertEqual("For G", warned.typedText)
        XCTAssertTrue(warned.warned)
        XCTAssertNil(warned.picked)
        let slipped = warned.keyIn(text)
        XCTAssertTrue(slipped.pickedWrong)
        XCTAssertEqual(.pasted(typed: "For G"), slipped.picked)
        XCTAssertEqual(1, slipped.missed)
        let again = slipped.next()
        XCTAssertEqual("", again.typedText)
        XCTAssertTrue(again.warned)
    }

    func testDeletingSeveralLettersAtOnceAndReplacingOneAreTyped() throws {
        let typing = keyLetters(try run(showsAddress: true), "For God so")
        XCTAssertEqual("For God ", typing.keyIn("For God ").typedText)
        XCTAssertEqual("For Gad ", typing.keyIn("For God ").keyIn("For Gad ").typedText)
        XCTAssertFalse(typing.keyIn("For God ").keyIn("For Gad ").warned)
    }

    func testANewTestStartsWithoutTheWarning() throws {
        let warned = try run(showsAddress: true).keyIn("For God")
        XCTAssertTrue(warned.warned)
        XCTAssertFalse(warned.replace(warned.tests[0]).warned)
    }

    func testLevelFiveRefusesPastingToo() throws {
        let typing = try checked(showsAddress: true).keyIn(text)
        XCTAssertEqual("", typing.typedText)
        XCTAssertTrue(typing.warned)
    }

    func testInsertedAtOnceCountsOnlyWhatCameIn() {
        XCTAssertEqual(1, TrainingRun.insertedAtOnce("For G", "For Go"))
        XCTAssertEqual(0, TrainingRun.insertedAtOnce("For God", "For"))
        XCTAssertEqual(1, TrainingRun.insertedAtOnce("For God", "For Gad"))
        XCTAssertEqual(2, TrainingRun.insertedAtOnce("teh", "the"))
        XCTAssertEqual(3, TrainingRun.insertedAtOnce("so so", "so so so"))
    }

    func testALongTestAtLevelFourOffersTheLevelBelowAfterFiveMinutes() throws {
        let typing = try run(showsAddress: true)
        XCTAssertNil(typing.stepBack(5 * 60_000 - 1))
        XCTAssertEqual(.three, typing.stepBack(5 * 60_000))
    }

    func testALongTestAtLevelFiveOffersTheLevelBelowAfterTenMinutes() throws {
        let typing = try checked(showsAddress: true)
        XCTAssertNil(typing.stepBack(10 * 60_000 - 1))
        XCTAssertEqual(.four, typing.stepBack(10 * 60_000))
    }

    func testTimeOffersNoLevelBelowOnceAnsweredRight() throws {
        XCTAssertNil(try run(showsAddress: true).type(text).stepBack(60 * 60_000))
    }
}
