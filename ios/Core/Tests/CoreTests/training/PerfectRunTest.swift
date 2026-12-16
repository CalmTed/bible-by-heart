import Core
import XCTest

final class PerfectRunTest: XCTestCase {
    private func john() throws -> Passage { try GeneratorFixtures.passage("j", try addr(42, 3, 16), maxLevel: .two) }
    private func entry(_ id: String, _ at: Int64, _ level: TestLevel, errorCount: Int = 0) -> HistoryEntry {
        GeneratorFixtures.entry(id, at, level, errorCount: errorCount)
    }

    func testCountsTheLatestErrorlessTestsAtTheHighestLevelUntilTheFirstThatIsNot() throws {
        let history = [entry("j", 4, .l21), entry("j", 1, .l20), entry("j", 3, .l20), entry("j", 2, .l20, errorCount: 1)]
        XCTAssertEqual(2, PerfectRun.of(history, try john()))
    }

    func testATestBelowTheHighestLevelEndsTheRun() throws {
        XCTAssertEqual(0, PerfectRun.of([entry("j", 1, .l20), entry("j", 2, .l11)], try john()))
    }

    func testATestAboveTheHighestLevelCounts() throws {
        XCTAssertEqual(1, PerfectRun.of([entry("j", 1, .l30)], try john()))
    }

    func testOtherPassagesTestsDoNotCountOrBreakTheRun() throws {
        XCTAssertEqual(1, PerfectRun.of([entry("j", 1, .l20), entry("x", 2, .l10, errorCount: 3)], try john()))
    }

    func testNoHistoryIsNoRun() throws {
        XCTAssertEqual(0, PerfectRun.of([], try john()))
    }
}
