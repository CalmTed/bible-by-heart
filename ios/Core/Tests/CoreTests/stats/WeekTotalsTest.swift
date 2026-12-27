import Core
import Foundation
import XCTest

final class WeekTotalsTest: XCTestCase {
    private func kyiv() throws -> TimeZone { try LocalTimes.kyiv() }

    /// A Sunday: its week runs from Monday 30 November.
    private func today() throws -> LocalDate { try LocalTimes.date("2026-12-06") }

    private func passage(_ id: String, _ address: Address, translationId: String? = "kjv", deleted: Bool = false) throws -> Passage {
        try Passage(id: id, updatedAt: 1, deleted: deleted, createdAt: 1, translationId: translationId, address: address, text: "")
    }

    private func john() throws -> Passage { try passage("john", try addr(42, 3, 16, 3, 18)) }

    private func psalm() throws -> Passage { try passage("psalm", try addr(18, 23, 1)) }

    private func at(_ text: String, _ zone: TimeZone? = nil) throws -> Int64 { try LocalTimes.at(text, try zone ?? kyiv()) }

    private func test(_ passage: Passage, _ session: String, _ tries: (Int64, Int64)...) -> HistoryEntry {
        let last = tries.last?.1 ?? 0
        return HistoryEntry(
            id: "h\(last)\(passage.id)", createdAt: last, sessionId: session, passageId: passage.id, level: .l10,
            tries: tries.map { TestTry(startedAt: $0.0, finishedAt: $0.1) }, question: TestQuestion(), errorCount: 3
        )
    }

    private func test(_ passage: Passage, _ finishedAt: Int64, session: String = "s") -> HistoryEntry {
        test(passage, session, (finishedAt - 1000, finishedAt))
    }

    private func totals(
        _ history: HistoryEntry...,
        metric: WeeklyMetric = .verses,
        passages: [Passage]? = nil,
        today: LocalDate? = nil,
        zone: TimeZone? = nil
    ) throws -> [Int] {
        let zone = try zone ?? kyiv()
        return try WeekTotals.of(
            HistoryDays.of(history, zone: zone), try passages ?? [john(), psalm()], metric, today: try today ?? self.today()
        ).map(\.total)
    }

    private func noHistory() -> HistoryDays {
        var days = HistoryDays.empty
        days.testsFrom = .min
        return days
    }

    func testTheWeekRunsMondayToSundayAroundToday() throws {
        let dates = try WeekTotals.of(noHistory(), [], .verses, today: try LocalTimes.date("2026-12-02")).map(\.date)
        XCTAssertEqual(
            try ["2026-11-30", "2026-12-01", "2026-12-02", "2026-12-03", "2026-12-04", "2026-12-05", "2026-12-06"].map(LocalTimes.date),
            dates
        )
        XCTAssertEqual(dates, try WeekTotals.of(noHistory(), [], .verses, today: try today()).map(\.date))
    }

    func testAWeekWithNoTrainingIsAllZeros() throws {
        XCTAssertEqual(Array(repeating: 0, count: 7), try totals())
    }

    func testVersesAddUpEveryTestOfThePassage() throws {
        let week = try totals(
            test(try john(), try at("2026-12-01T09:00")), test(try john(), try at("2026-12-01T09:05")),
            test(try psalm(), try at("2026-12-01T09:10")), test(try psalm(), try at("2026-12-06T21:00"))
        )
        XCTAssertEqual([0, 7, 0, 0, 0, 0, 1], week)
    }

    func testVersesAreCountedInThePassagesOwnNumbering() throws {
        // Daniel 3 runs to 30 verses in the KJV and to 100 in the Synodal.
        let kjv = try passage("kjv", try addr(26, 3, 1, 4, 1))
        let synodal = try passage("syn", try addr(26, 3, 1, 4, 1), translationId: "rus-syn")
        let week = try totals(test(kjv, try at("2026-12-02T09:00")), test(synodal, try at("2026-12-03T09:00")), passages: [kjv, synodal])
        XCTAssertEqual([0, 0, 31, 101, 0, 0, 0], week)
    }

    func testADeletedPassageStillCountsItsVersesAndAnUnknownOneNone() throws {
        let gone = try passage("gone", try addr(42, 3, 16, 3, 17), deleted: true)
        let unknown = try passage("unknown", try addr(0, 1, 1, 1, 5))
        let week = try totals(test(gone, try at("2026-12-04T09:00")), test(unknown, try at("2026-12-04T10:00")), passages: [gone])
        XCTAssertEqual([0, 0, 0, 0, 2, 0, 0], week)
    }

    func testADayIsTrainedWhenAnyTestCountsForItEvenOneThatAddsNoVerses() throws {
        let unknown = try passage("unknown", try addr(0, 1, 1, 1, 5))
        let week = try WeekTotals.of(
            HistoryDays.of([test(unknown, try at("2026-12-03T10:00"))], zone: try kyiv()), [], .verses, today: try today()
        )
        XCTAssertEqual([false, false, false, true, false, false, false], week.map(\.trained))
        XCTAssertEqual(0, week[3].total)
    }

    func testMinutesAddUpEveryTryAndRoundUpOnceForTheDay() throws {
        let morning = try at("2026-12-05T09:00")
        let sunday = try at("2026-12-06T09:00")
        let week = try totals(
            // Two tries of 40 s and 50 s, then two tests of 20 s: 130 s in all, so 3 minutes.
            test(try john(), "a", (morning, morning + 40_000), (morning + 60_000, morning + 110_000)),
            test(try psalm(), "a", (morning + 200_000, morning + 220_000)),
            test(try psalm(), "b", (morning + 300_000, morning + 320_000)),
            test(try psalm(), "c", (sunday, sunday + 1)),
            metric: .minutes
        )
        XCTAssertEqual([0, 0, 0, 0, 0, 3, 1], week)
    }

    func testATryWhoseClockWentBackAddsNoMinutes() throws {
        let morning = try at("2026-12-05T09:00")
        let week = try totals(
            test(try john(), "a", (morning, morning + 90_000)),
            test(try psalm(), "a", (morning + 600_000, morning + 300_000)),
            metric: .minutes
        )
        XCTAssertEqual([0, 0, 0, 0, 0, 2, 0], week)
    }

    func testSessionsCountEachSessionOnce() throws {
        let week = try totals(
            test(try john(), try at("2026-12-03T09:00"), session: "a"), test(try psalm(), try at("2026-12-03T09:01"), session: "a"),
            test(try john(), try at("2026-12-03T19:00"), session: "b"), test(try john(), try at("2026-12-04T09:00"), session: "b"),
            metric: .sessions
        )
        XCTAssertEqual([0, 0, 0, 2, 1, 0, 0], week)
    }

    func testOnlyThisWeeksTestsCount() throws {
        let week = try totals(
            test(try john(), try at("2026-11-29T23:59"), session: "a"), test(try john(), try at("2026-11-30T00:01"), session: "b"),
            test(try psalm(), try at("2026-12-06T23:59"), session: "c"), test(try psalm(), try at("2026-12-07T00:01"), session: "d")
        )
        XCTAssertEqual([3, 0, 0, 0, 0, 0, 1], week)
    }

    func testATestCountsForTheDayItsLastTryFinished() throws {
        let week = try totals(
            test(
                try john(), "s", (try at("2026-12-01T23:49"), try at("2026-12-01T23:50")),
                (try at("2026-12-02T00:00"), try at("2026-12-02T00:01")))
        )
        XCTAssertEqual([0, 0, 3, 0, 0, 0, 0], week)
    }

    func testAnEveningTestWestOfGreenwichCountsForThatEvening() throws {
        // 21:00 on Sunday in New York is already Monday in UTC.
        let newYork = try LocalTimes.zone("America/New_York")
        let week = try totals(test(try psalm(), try at("2026-12-06T21:00", newYork)), zone: newYork)
        XCTAssertEqual([0, 0, 0, 0, 0, 0, 1], week)
    }

    func testDaysAroundTheAutumnClockChangeKeepTheirOwnTests() throws {
        // Sunday 25 October 2026 lasts 25 hours in Kyiv.
        let week = try totals(
            test(try psalm(), try at("2026-10-24T23:50")), test(try psalm(), try at("2026-10-25T00:10")),
            test(try psalm(), try at("2026-10-25T23:50")), test(try psalm(), try at("2026-10-26T00:05")),
            today: try LocalTimes.date("2026-10-25")
        )
        XCTAssertEqual([0, 0, 0, 0, 0, 1, 2], week)
    }

    func testDaysAroundTheSpringClockChangeKeepTheirOwnTests() throws {
        // Sunday 29 March 2026 lasts 23 hours in Kyiv; the week after starts on the 30th.
        let week = try totals(
            test(try psalm(), try at("2026-03-29T00:10")), test(try psalm(), try at("2026-03-29T23:50")),
            test(try psalm(), try at("2026-03-30T00:05")),
            today: try LocalTimes.date("2026-03-30")
        )
        XCTAssertEqual([1, 0, 0, 0, 0, 0, 0], week)
    }

    func testTheMondayOfADayBefore1970IsAMondayToo() throws {
        // 1 January 1969 was a Wednesday.
        XCTAssertEqual(try LocalTimes.date("1968-12-30"), WeekTotals.monday(try LocalTimes.date("1969-01-01")))
        XCTAssertEqual(try LocalTimes.date("1969-12-29"), WeekTotals.monday(try LocalTimes.date("1970-01-04")))
    }
}
