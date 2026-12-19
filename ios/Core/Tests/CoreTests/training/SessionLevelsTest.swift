import Core
import XCTest

final class SessionLevelsTest: XCTestCase {
    private let freely = LevelRise(automatic: true, target: .five)
    private let byHand = LevelRise(automatic: false, target: .five)

    private func atTwo() throws -> Passage {
        var passage = try GeneratorFixtures.passage("john", try addr(42, 3, 16), maxLevel: .two)
        passage.levelReachedAt = [.two: 5]
        return passage
    }

    func testTakingAnOfferedLevelTrainsAtItAndOffersItNoMore() throws {
        var offered = try atTwo()
        offered.level = .one
        offered.levelUpAvailable = true
        let taken = SessionLevels.take(offered)
        XCTAssertEqual(.two, taken.level)
        XCTAssertEqual(.two, taken.maxLevel)
        XCTAssertFalse(taken.levelUpAvailable)
        XCTAssertEqual(offered.levelReachedAt, taken.levelReachedAt)
    }

    func testTakingWhenNoLevelIsOfferedChangesNothing() throws {
        var below = try atTwo()
        below.level = .one
        XCTAssertEqual(below, SessionLevels.take(below))
        var atTop = try atTwo()
        atTop.levelUpAvailable = true
        XCTAssertEqual(atTop, SessionLevels.take(atTop))
    }

    func testAFullPerfectRunEarnsTheNextLevelAndTakesItWhenLevelsRiseByThemselves() throws {
        let history = GeneratorFixtures.perfectRun("john", TestRules.perfectRunToLevelUp, .l20)
        let after = SessionLevels.afterSession(try atTwo(), history, freely, now: 9)
        XCTAssertEqual(.three, after.maxLevel)
        XCTAssertEqual(.three, after.level)
        XCTAssertFalse(after.levelUpAvailable)
        XCTAssertEqual(9, after.levelReachedAt[.three])
    }

    func testWithoutAutoLevelUpTheLevelIsOfferedAndTheOldOneKept() throws {
        let history = GeneratorFixtures.perfectRun("john", TestRules.perfectRunToLevelUp, .l20)
        let after = SessionLevels.afterSession(try atTwo(), history, byHand, now: 9)
        XCTAssertEqual(.three, after.maxLevel)
        XCTAssertEqual(.two, after.level)
        XCTAssertTrue(after.levelUpAvailable)
    }

    func testAShortRunOrATestBelowTheTopLevelEarnsNothing() throws {
        let short = GeneratorFixtures.perfectRun("john", TestRules.perfectRunToLevelUp - 1, .l20)
        XCTAssertEqual(try atTwo(), SessionLevels.afterSession(try atTwo(), short, freely, now: 9))
        let lower = GeneratorFixtures.perfectRun("john", TestRules.perfectRunToLevelUp, .l10)
        XCTAssertEqual(try atTwo(), SessionLevels.afterSession(try atTwo(), lower, freely, now: 9))
    }

    func testTheLastLevelEarnsNothingMore() throws {
        let top = try GeneratorFixtures.passage("john", try addr(42, 3, 16), maxLevel: .five)
        let history = GeneratorFixtures.perfectRun("john", TestRules.perfectRunToLevelUp, .l50)
        XCTAssertEqual(top, SessionLevels.afterSession(top, history, freely, now: 9))
    }

    func testSteppingBackLowersBothLevelsAndForgetsWhenTheHigherOnesWereReached() throws {
        var atFour = try GeneratorFixtures.passage("john", try addr(42, 3, 16), maxLevel: .four)
        atFour.levelUpAvailable = true
        atFour.levelReachedAt = [.two: 1, .three: 2, .four: 3]
        let back = SessionLevels.stepBack(atFour, .three)
        XCTAssertEqual(.three, back.level)
        XCTAssertEqual(.three, back.maxLevel)
        XCTAssertFalse(back.levelUpAvailable)
        XCTAssertEqual([.two: 1, .three: 2], back.levelReachedAt)
    }

    func testSteppingBackFromALevelNotEarnedNeverRaisesThePassage() throws {
        let back = SessionLevels.stepBack(try atTwo(), .four)
        XCTAssertEqual(.two, back.level)
        XCTAssertEqual(.two, back.maxLevel)
    }
}
