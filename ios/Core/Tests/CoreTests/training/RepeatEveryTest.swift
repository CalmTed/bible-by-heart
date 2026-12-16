import Core
import XCTest

final class RepeatEveryTest: XCTestCase {
    private let day: Int64 = 24 * 60 * 60 * 1000

    private func passage(_ every: Int?, reminderOn: Bool? = nil) throws -> Passage {
        try Passage(
            id: "p", updatedAt: 1, createdAt: 1, translationId: "kjv", address: try addr(42, 3, 16), text: "For God",
            repeatEveryDays: every, repeatReminderOn: reminderOn ?? (every != nil)
        )
    }

    func testAPassageIsDueOnceItsDayHasBegunAndOnlyWhileItIsRepeated() throws {
        let every = try passage(3)
        XCTAssertFalse(RepeatEvery.due(every, 0, 3 * day))
        XCTAssertTrue(RepeatEvery.due(every, 0, 3 * day + 1))
        XCTAssertTrue(RepeatEvery.due(every, nil, 4 * day))
        XCTAssertFalse(RepeatEvery.due(try passage(3, reminderOn: false), 0, 10 * day))
        XCTAssertFalse(RepeatEvery.due(try passage(nil), 0, 10 * day))
    }

    func testARepeatStoredWithItsReminderOffIsNotRepeated() throws {
        XCTAssertNil(RepeatEvery.days(try passage(7, reminderOn: false)))
        XCTAssertEqual(7, RepeatEvery.days(try passage(7)))
    }

    func testTheNextDayIsTheDayItIsDueOnAndTodayOnceThatHasCome() throws {
        let today = try LocalDate(year: 2026, month: 12, day: 10)
        let trained = today.epochDay * day + 15 * 60 * 60 * 1000
        XCTAssertEqual(try LocalDate(year: 2026, month: 12, day: 17), RepeatEvery.nextDay(7, trained, today))
        XCTAssertEqual(try LocalDate(year: 2026, month: 12, day: 11), RepeatEvery.nextDay(1, trained, today))
        let later = try LocalDate(year: 2026, month: 12, day: 20)
        XCTAssertEqual(later, RepeatEvery.nextDay(7, trained, later))
        XCTAssertEqual(today, RepeatEvery.nextDay(7, nil, today))
    }

    func testTheNextDayAgreesWithWhenItIsDue() throws {
        let trained = 20_000 * day + 5
        let next = RepeatEvery.nextDay(3, trained, LocalDate(epochDay: 20_000))
        XCTAssertFalse(RepeatEvery.due(try passage(3), trained, next.epochDay * day))
        XCTAssertTrue(RepeatEvery.due(try passage(3), trained, next.epochDay * day + 1))
    }

    func testMoreAndFewerStepByADayFromNotRepeatedUpToTheMost() {
        XCTAssertEqual(1, RepeatEvery.more(nil))
        XCTAssertEqual(8, RepeatEvery.more(7))
        XCTAssertEqual(RepeatEvery.most, RepeatEvery.more(RepeatEvery.most))
        XCTAssertEqual(6, RepeatEvery.fewer(7))
        XCTAssertNil(RepeatEvery.fewer(1))
        XCTAssertNil(RepeatEvery.fewer(nil))
        XCTAssertEqual(RepeatEvery.most, RepeatEvery.fewer(RepeatEvery.most + 50))
    }

    func testSettingTheDaysTurnsTheRepeatOnAndNilTurnsItOff() throws {
        let on = RepeatEvery.set(try passage(nil), 5)
        XCTAssertEqual(5, RepeatEvery.days(on))
        let off = RepeatEvery.set(on, nil)
        XCTAssertNil(off.repeatEveryDays)
        XCTAssertFalse(off.repeatReminderOn)
    }
}
