import Core
import Foundation
import XCTest

final class SpacedGapTest: XCTestCase {
    private let zone = TimeZone(secondsFromGMT: 0) ?? .current
    private let dayMs: Int64 = 86_400_000

    private func start() throws -> LocalDate { try LocalDate(year: 2026, month: 1, day: 1) }

    /// A test on the day `day` after the start, at noon, `slipped` or clean.
    private func test(_ day: Int, slipped: Bool = false, hour: Int = 12) throws -> TestOutcome {
        TestOutcome(at: try start().plusDays(Int64(day)).epochDay * dayMs + Int64(hour) * 3_600_000, slipped: slipped)
    }

    func testCleanDaysOnTimeLengthenTheRestOneStepAtATime() throws {
        var day = 0
        var tests: [TestOutcome] = []
        var rests: [Int] = []
        for _ in 0..<(SpacedGap.days.count + 2) {
            tests.append(try test(day))
            let standing = try XCTUnwrap(SpacedGap.of(tests, zone))
            rests.append(standing.days)
            day += standing.days
        }
        XCTAssertEqual([1, 3, 7, 14, 30, 60, 120, 240, 365, 365, 365], rests)
    }

    func testASlipShortensTheRestByOneStepAndNeverBelowTheFirst() throws {
        let clean = [try test(0), try test(1), try test(4), try test(11)]
        XCTAssertEqual(14, SpacedGap.of(clean, zone)?.days)
        XCTAssertEqual(7, SpacedGap.of(clean + [try test(25, slipped: true)], zone)?.days)
        XCTAssertEqual(1, SpacedGap.of([try test(0, slipped: true), try test(1, slipped: true)], zone)?.days)
    }

    func testADayWithAnySlipCountsAsSlippedHoweverManyCleanTestsItHas() throws {
        let day = [try test(0), try test(1), try test(4, hour: 9), try test(4, slipped: true, hour: 10), try test(4, hour: 11)]
        XCTAssertEqual(1, SpacedGap.of(day, zone)?.days)
    }

    func testACleanDayBeforeHalfTheRestChangesNothingButTheLastDayTrained() throws {
        let early = SpacedGap.of([try test(0), try test(1), try test(2)], zone)
        XCTAssertEqual(3, early?.days)
        XCTAssertEqual(try start().plusDays(4), early?.dueDay, "the rest runs on from where it began")
        XCTAssertEqual(try start().plusDays(2), early?.lastDay)
        XCTAssertEqual(7, SpacedGap.of([try test(0), try test(1), try test(2), try test(3)], zone)?.days)
    }

    func testACleanDayGrowsTheRestOnceHalfOfItHasPassed() throws {
        let week = [try test(0), try test(1), try test(4)]
        XCTAssertEqual(7, SpacedGap.of(week, zone)?.days)
        XCTAssertEqual(7, SpacedGap.of(week + [try test(7)], zone)?.days)
        XCTAssertEqual(14, SpacedGap.of(week + [try test(8)], zone)?.days)
    }

    func testManyTestsOnOneDayLengthenTheRestOnce() throws {
        XCTAssertEqual(1, SpacedGap.of([try test(0, hour: 8), try test(0, hour: 9), try test(0, hour: 20)], zone)?.days)
    }

    func testDueFromTheDayTheRestIsOver() throws {
        let standing = SpacedGap.Standing(step: 2, restFrom: try start(), lastDay: try start().plusDays(5))
        XCTAssertFalse(standing.dueOn(try start().plusDays(6)))
        XCTAssertTrue(standing.dueOn(try start().plusDays(7)))
        XCTAssertEqual(3.0 / 7, standing.restPassed(try start().plusDays(3)), accuracy: 0.0001)
        XCTAssertEqual(2.0, standing.restPassed(try start().plusDays(14)), accuracy: 0.0001)
        XCTAssertEqual(1.0, standing.sinceTrained(try start().plusDays(12)), accuracy: 0.0001)
    }

    func testNoTestsNoStanding() {
        XCTAssertNil(SpacedGap.of([], zone))
    }

    func testTheRestGrewInASessionOnlyWhenItsCleanTestsCameOnTime() throws {
        let earlier = [try test(0), try test(1)]
        let session = [try test(4, hour: 9), try test(4, hour: 10)]
        let from = session[0].at
        let until = session[1].at
        XCTAssertEqual(7, SpacedGap.grewTo(earlier + session, from, until, zone))
        let early = try test(2)
        XCTAssertNil(SpacedGap.grewTo(earlier + [early], early.at, early.at, zone), "too early")
        let slipped = try test(4, slipped: true)
        XCTAssertNil(SpacedGap.grewTo(earlier + [slipped], slipped.at, slipped.at, zone), "slipped")
        let first = try test(0)
        XCTAssertNil(SpacedGap.grewTo([first], first.at, first.at, zone), "first day ever")
        let evening = try test(4, hour: 20)
        XCTAssertNil(SpacedGap.grewTo(earlier + session + [evening], evening.at, evening.at, zone), "grown earlier the same day")
        XCTAssertEqual(7, SpacedGap.grewTo(earlier + session + [try test(11)], from, until, zone), "later tests are not the session's")
    }
}
