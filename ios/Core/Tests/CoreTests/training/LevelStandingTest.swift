import Core
import XCTest

final class LevelStandingTest: XCTestCase {
    private func standing(_ maxLevel: PassageLevel, perfectRun: Int = 0, levelUpAvailable: Bool = false) throws -> LevelStanding {
        var passage = try GeneratorFixtures.passage("j", try addr(42, 3, 16), maxLevel: maxLevel)
        passage.levelUpAvailable = levelUpAvailable
        return LevelStanding(passage: passage, perfectRun: perfectRun)
    }

    func testCountsThePerfectTestsLeftAtTheHighestLevel() throws {
        XCTAssertEqual(TestRules.perfectRunToLevelUp, try standing(.one).runsLeft(.one))
        XCTAssertEqual(TestRules.perfectRunToLevelUp - 3, try standing(.two, perfectRun: 3).runsLeft(.two))
    }

    func testAlwaysLeavesAtLeastOneTestWhileTheLevelIsNotRaised() throws {
        XCTAssertEqual(1, try standing(.one, perfectRun: TestRules.perfectRunToLevelUp + 2).runsLeft(.one))
    }

    func testCountsNothingBelowTheHighestLevelOrAtTheLast() throws {
        XCTAssertNil(try standing(.three).runsLeft(.two))
        XCTAssertNil(try standing(.five).runsLeft(.five))
    }

    func testOffersTheEarnedLevelOnlyBelowItAndOnlyWhileNotTaken() throws {
        XCTAssertEqual(.three, try standing(.three, levelUpAvailable: true).ready(.two))
        XCTAssertNil(try standing(.three, levelUpAvailable: true).ready(.three))
        XCTAssertNil(try standing(.three).ready(.two))
    }

    func testReadsThePerfectRunFromTheHistory() throws {
        let john = try GeneratorFixtures.passage("j", try addr(42, 3, 16))
        let history = [GeneratorFixtures.entry("j", 1), GeneratorFixtures.entry("j", 2, errorCount: 1), GeneratorFixtures.entry("j", 3)]
        XCTAssertEqual(LevelStanding(passage: john, perfectRun: 1), LevelStanding.of(john, history))
    }
}
