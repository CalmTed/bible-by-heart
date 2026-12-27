import Core
import Foundation
import XCTest

final class MilestoneTest: XCTestCase {
    private let minute: Int64 = 60_000
    private var count = 0

    private func kyiv() throws -> TimeZone { try LocalTimes.kyiv() }
    private func at(_ text: String) throws -> Int64 { try LocalTimes.at(text, try kyiv()) }
    private func now() throws -> Int64 { try at("2026-12-07T20:00") }

    /// Ten verses, John 3:1–10.
    private func passage(_ id: String, _ reached: [PassageLevel: Int64] = [:], deleted: Bool = false) throws -> Passage {
        try Passage(
            id: id, updatedAt: 1, deleted: deleted, createdAt: try at("2025-01-01T00:00"), translationId: "kjv",
            address: try Address(book: 42, startChapter: 3, startVerse: 1, endChapter: 3, endVerse: 10), text: "",
            level: reached.keys.max { $0.number < $1.number } ?? .one, levelReachedAt: reached
        )
    }

    private func test(_ finishedAt: Int64, minutes: Int64 = 1) -> HistoryEntry {
        count += 1
        return HistoryEntry(
            id: "h\(count)", createdAt: finishedAt, sessionId: "s", passageId: "p", level: .l10,
            tries: [TestTry(startedAt: finishedAt - minutes * minute, finishedAt: finishedAt)], question: TestQuestion(), errorCount: 3
        )
    }

    /// Days in a row ending today, or only up to yesterday when not `today`.
    private func streak(_ days: Int, today: Bool = true) -> Streak { Streak(days, today: today) }

    private func milestone(_ history: [HistoryEntry] = [], _ passages: [Passage] = [], streak: Streak? = nil) throws -> Milestone? {
        Milestone.of(HistoryDays.of(history, zone: try kyiv()), passages, streak ?? self.streak(1), now: try now(), zone: try kyiv())
    }

    private func allOf(_ history: HistoryDays, _ passages: [Passage], _ streak: Streak) throws -> [Milestone] {
        Milestone.allOf(history, passages, streak, now: try now(), zone: try kyiv())
    }

    /// The days in a row from `first` to today.
    private func daysSince(_ first: String) throws -> Int {
        Int(try LocalTimes.date("2026-12-07").epochDay - LocalTimes.date(first).epochDay + 1)
    }

    func testAStreakClosesAMonthTheDayBeforeItsStartingDateComesAgain() throws {
        XCTAssertEqual(.streakMonths(1), try milestone(streak: streak(try daysSince("2026-11-08"))))
        XCTAssertNil(try milestone(streak: streak(try daysSince("2026-11-07"))))
        XCTAssertNil(try milestone(streak: streak(try daysSince("2026-11-09"))))
    }

    func testAStreakCountsWholeMonthsAndYears() throws {
        XCTAssertEqual(.streakMonths(12), try milestone(streak: streak(try daysSince("2025-12-08"))))
        XCTAssertEqual(.streakMonths(24), try milestone(streak: streak(try daysSince("2024-12-08"))))
    }

    func testAStreakNotTrainedTodayIsNotCelebrated() throws {
        XCTAssertNil(try milestone(streak: streak(try daysSince("2026-11-08"), today: false)))
    }

    func testAStreakCelebratesTenDaysFiveHundredAndAThousand() throws {
        XCTAssertEqual(.streakDays(10), try milestone(streak: streak(10)))
        XCTAssertEqual(.streakDays(500), try milestone(streak: streak(500)))
        XCTAssertEqual(.streakDays(1000), try milestone(streak: streak(1000)))
        XCTAssertNil(try milestone(streak: streak(11)))
        XCTAssertNil(try milestone(streak: streak(100)))
    }

    func testAStreakCelebratesOneAndSixMonthsAndWholeYearsOnly() throws {
        XCTAssertEqual(.streakMonths(6), try milestone(streak: streak(try daysSince("2026-06-08"))))
        XCTAssertNil(try milestone(streak: streak(try daysSince("2026-07-08"))))
        XCTAssertNil(try milestone(streak: streak(try daysSince("2026-03-08"))))
        XCTAssertEqual(.streakMonths(36), try milestone(streak: streak(try daysSince("2023-12-08"))))
    }

    func testTheStreakStepsInOrderAreTheWholeNumbersAsked() {
        XCTAssertEqual([1, 6, 12, 24, 36], Milestone.streakMonthSteps(upTo: 36))
        XCTAssertEqual([10, 500, 1000], Milestone.streakDaySteps)
    }

    func testVersesLearnedCelebrateTheStepPassedToday() throws {
        let before = [try passage("old", [.five: try at("2026-12-06T10:00")])]
        let reachedToday = try passage("new", [.five: try at("2026-12-07T10:00")])
        XCTAssertEqual(.versesLearned(20), try milestone([], before + [reachedToday]))
        XCTAssertNil(try milestone([], before))
    }

    func testOnlyTheLargestStepPassedTodayIsCelebrated() throws {
        let today = try at("2026-12-07T10:00")
        let passages = try (1...3).map { try passage("p\($0)", [.five: today]) }
        XCTAssertEqual(.versesLearned(20), try milestone([], passages))
    }

    func testALevelBelowFiveOrADeletedPassageAddsNoVerses() throws {
        let today = try at("2026-12-07T10:00")
        XCTAssertNil(try milestone([], [try passage("four", [.four: today])]))
        XCTAssertNil(try milestone([], [try passage("gone", [.five: today], deleted: true)]))
    }

    func testAPassageThatDroppedBelowFiveAddsNoVerses() throws {
        let today = try at("2026-12-07T10:00")
        var dropped = try passage("dropped", [.five: today])
        dropped.level = .four
        XCTAssertEqual(.versesLearned(5), try milestone([], [dropped, try passage("kept", [.five: today])]))
    }

    func testTheStepsOfVersesAndPassagesBeginAtFiveTwentyFiftyAndAHundred() {
        XCTAssertEqual([5, 20, 50, 100], Array(Milestone.verseSteps.prefix(4)))
        XCTAssertEqual([5, 20, 50, 100], Array(Milestone.passageSteps.prefix(4)))
    }

    func testPassagesLearnedCelebrateTheStepPassedToday() throws {
        let yesterday = try at("2026-12-06T10:00")
        let passages =
            try (1...4).map { try passage("old\($0)", [.five: yesterday]) }
            + [try passage("new", [.five: try at("2026-12-07T10:00")])]
        XCTAssertEqual([.versesLearned(50), .passagesLearned(5)], try allOf(.empty, passages, streak(1)))
    }

    private func lastMonth() throws -> [HistoryEntry] {
        [test(try at("2026-11-01T10:00"), minutes: 30), test(try at("2026-11-20T10:00"), minutes: 20)]
    }

    func testTheHoursOfAllTrainingAreCelebratedOnTheDayTheyPassAWholeStep() throws {
        XCTAssertEqual(.trainingHours(1), try milestone(try lastMonth() + [test(try at("2026-12-07T10:00"), minutes: 10)]))
        XCTAssertNil(try milestone(try lastMonth() + [test(try at("2026-12-07T10:00"), minutes: 9)]))
        XCTAssertNil(
            try milestone(try lastMonth() + [test(try at("2026-12-06T10:00"), minutes: 10), test(try at("2026-12-07T10:00"), minutes: 10)])
        )
    }

    func testTheRepetitionsOfAllTrainingAreCelebratedAtAHundred() throws {
        let start = try at("2026-11-01T10:00")
        let earlier = (1...99).map { test(start + Int64($0) * minute, minutes: 0) }
        XCTAssertEqual(.repetitions(100), try milestone(earlier + [test(try at("2026-12-07T10:00"), minutes: 0)]))
        XCTAssertNil(try milestone(Array(earlier.dropFirst()) + [test(try at("2026-12-07T10:00"), minutes: 0)]))
    }

    func testALongTrainingOrManyLevelsInADayIsNoMilestone() throws {
        let history = try lastMonth() + [test(try at("2026-12-07T10:00"), minutes: 5)]
        let today = try at("2026-12-07T10:00")
        let passages = [try passage("a", [.two: today]), try passage("b", [.three: today])]
        XCTAssertEqual([], try allOf(HistoryDays.of(history, zone: try kyiv()), passages, streak(1)))
    }

    func testAFirstTrainingIsCelebratedAsTheFirst() throws {
        let history = [test(try at("2026-12-07T10:00"), minutes: 20), test(try at("2026-12-07T15:00"), minutes: 30)]
        XCTAssertEqual([.firstTraining], try allOf(HistoryDays.of(history, zone: try kyiv()), [], streak(1)))
    }

    func testTheFirstTrainingIsCelebratedOnlyOnItsDay() throws {
        XCTAssertNil(try milestone([test(try at("2026-12-06T10:00")), test(try at("2026-12-07T10:00"))], streak: streak(2)))
        XCTAssertNil(try milestone([test(try at("2026-12-06T10:00"))], streak: streak(1, today: false)))
    }

    func testAllMilestonesOfTheDayComeInTheirOrder() throws {
        let today = try at("2026-12-07T10:00")
        let start = try at("2026-11-01T10:00")
        let earlier = (1...99).map { test(start + Int64($0) * minute, minutes: 0) }
        let history = try lastMonth() + Array(earlier.dropFirst(2)) + [test(today, minutes: 60)]
        let learned = try (1...5).map { try passage("p\($0)", [.five: today]) }
        let month = streak(try daysSince("2026-11-08"))
        XCTAssertEqual(
            [.streakMonths(1), .versesLearned(50), .passagesLearned(5), .trainingHours(1), .repetitions(100)],
            try allOf(HistoryDays.of(history, zone: try kyiv()), learned, month)
        )
        XCTAssertEqual(.streakMonths(1), try milestone(history, learned, streak: month))
    }

    func testTheWayToTheNextStreakStepCountsTheRunsOwnMonths() throws {
        // A run from the 8th of November, trained today, the 7th of December: thirty days, one month.
        let progress = Milestone.progress(.empty, [], streak(30), now: try now(), zone: try kyiv()).first
        XCTAssertEqual(Milestone.Progress(.streakMonths(6), amount: 30, target: 181), progress)
    }

    func testAKindPastItsLastStepHasNoNextMilestone() throws {
        let learned = try at("2026-12-01T10:00")
        let passages = try (1...1001).map { try passage("p\($0)", [.five: learned]) }
        let kinds = Milestone.progress(.empty, passages, streak(0, today: false), now: try now(), zone: try kyiv()).map { progress in
            switch progress.next {
            case .streakDays: "days"
            case .versesLearned: "verses"
            case .trainingHours: "hours"
            case .repetitions: "repetitions"
            default: "other"
            }
        }
        XCTAssertEqual(["days", "verses", "hours", "repetitions"], kinds)
    }

    func testNothingTrainedTodayIsNothingReached() throws {
        XCTAssertNil(try milestone(try lastMonth(), streak: streak(0, today: false)))
    }
}
