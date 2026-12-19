import Core
import XCTest

final class RepeatEveryTest: XCTestCase {
    private func trained() throws -> LocalDate { try LocalDate(year: 2026, month: 12, day: 10) }

    private func passage(_ every: Int?, reminderOn: Bool? = nil) throws -> Passage {
        try Passage(
            id: "p", updatedAt: 1, createdAt: 1, translationId: "kjv", address: try addr(42, 3, 16), text: "For God",
            repeatEveryDays: every, repeatReminderOn: reminderOn ?? (every != nil)
        )
    }

    func testAPassageIsDueOnceItsDayHasBegunAndOnlyWhileItIsRepeated() throws {
        let every = try passage(3)
        let trained = try trained()
        XCTAssertFalse(RepeatEvery.due(every, trained, trained.plusDays(2)))
        XCTAssertTrue(RepeatEvery.due(every, trained, trained.plusDays(3)))
        XCTAssertTrue(RepeatEvery.due(every, nil, trained))
        XCTAssertFalse(RepeatEvery.due(try passage(3, reminderOn: false), trained, trained.plusDays(10)))
        XCTAssertFalse(RepeatEvery.due(try passage(nil), trained, trained.plusDays(10)))
    }

    func testARepeatStoredWithItsReminderOffIsNotRepeated() throws {
        XCTAssertNil(RepeatEvery.days(try passage(7, reminderOn: false)))
        XCTAssertEqual(7, RepeatEvery.days(try passage(7)))
    }

    func testTheNextDayIsTheDayItIsDueOnAndTodayOnceThatHasCome() throws {
        let trained = try trained()
        let today = trained
        XCTAssertEqual(try LocalDate(year: 2026, month: 12, day: 17), RepeatEvery.nextDay(7, trained, today))
        XCTAssertEqual(try LocalDate(year: 2026, month: 12, day: 11), RepeatEvery.nextDay(1, trained, today))
        let later = try LocalDate(year: 2026, month: 12, day: 20)
        XCTAssertEqual(later, RepeatEvery.nextDay(7, trained, later))
        XCTAssertEqual(today, RepeatEvery.nextDay(7, nil, today))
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
