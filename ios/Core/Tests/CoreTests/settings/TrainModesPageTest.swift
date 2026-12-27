#if canImport(SQLite3) || canImport(WinSQLite3)
    @testable import Core
    import XCTest

    final class TrainModesPageTest: XCTestCase {
        private let daily = TrainMode(id: "daily", updatedAt: 1, name: "Daily")
        private let weekly = TrainMode(id: "weekly", updatedAt: 1, name: "Weekly")
        private let paused = TrainMode(id: "paused", updatedAt: 1, name: "Paused", enabled: false)

        private func page(_ modes: TrainMode..., activeId: String? = nil) -> TrainModesPage {
            TrainModesPage.of(modes, [], developerMode: false, activeId: activeId)
        }

        func testTheModesAreListedInTheOrderStoredWithTheirNamesAndEnabledState() {
            let lines = page(daily, paused).modes
            XCTAssertEqual(["daily", "paused"], lines.map(\.id))
            XCTAssertEqual([true, false], lines.map(\.enabled))
            XCTAssertEqual("Daily", lines[0].name)
        }

        func testASessionStartsWithTheChosenModeWhenItIsEnabled() {
            XCTAssertEqual("weekly", page(daily, weekly, activeId: "weekly").startingId)
        }

        func testASessionStartsWithTheFirstEnabledModeWhenNoneIsChosenOrTheChosenOneIsDisabledOrGone() {
            XCTAssertEqual("daily", page(daily, weekly).startingId)
            XCTAssertEqual("daily", page(daily, weekly, activeId: "gone").startingId)
            XCTAssertEqual("daily", page(daily, paused, activeId: "paused").startingId)
        }

        func testNoSessionStartsWhenNoModeIsEnabled() {
            XCTAssertNil(page(paused).startingId)
            XCTAssertNil(page().startingId)
        }

        func testANewModeIsEnabledAndNamedAsGiven() {
            XCTAssertEqual(
                TrainMode(id: "fresh", updatedAt: 5, name: "New mode"), TrainModesPage.newMode([daily], "New mode", now: 5) { "fresh" })
        }

        func testNoModeIsAddedToAPageThatHoldsFiveModes() {
            let five = (1...TrainModesPage.maxModes).map { TrainMode(id: "m\($0)", updatedAt: 1, name: "m\($0)") }
            XCTAssertNil(TrainModesPage.newMode(five, "New mode", now: 5) { "sixth" })
            XCTAssertFalse(TrainModesPage.of(five, [], developerMode: false, activeId: nil).canAdd)
        }

        func testAPageWithRoomAcceptsAMode() {
            XCTAssertTrue(page(daily, weekly).canAdd)
            XCTAssertTrue(page().canAdd)
        }

        func testAddingStoresAModeUntilThePageIsFull() throws {
            let db = try newAppDatabase("train-modes-page")
            defer { db.close() }
            let parts = Storage.Parts(db, clock: { 1_000 })
            let before = try parts.trainModes.all().count
            var n = 0
            while try TrainModesPage.add(
                parts, "New mode", now: 5,
                newId: {
                    n += 1
                    return "new\(n)"
                })
            {}
            XCTAssertEqual(TrainModesPage.maxModes, try parts.trainModes.all().count)
            XCTAssertEqual(TrainModesPage.maxModes - before, n)
            XCTAssertFalse(try TrainModesPage.load(parts).canAdd)
        }
    }
#endif
