#if canImport(SQLite3) || canImport(WinSQLite3)
    @testable import Core
    import XCTest

    final class SettingsPageTest: XCTestCase {
        private let gospel = Tag(id: "t1", updatedAt: 1, name: "Gospel")
        private let comfort = Tag(id: "t2", updatedAt: 1, name: "Comfort")
        private let archive = Tag(id: "a", updatedAt: 1, name: Tag.archivedName)

        func testASwipeCanPutEveryTagButTheArchiveInTheOrderTheyWereMade() {
            let page = SettingsPage.of(Settings(), [gospel, archive, comfort])
            XCTAssertEqual([gospel, comfort], page.swipeTags)
        }

        func testTheSwipeTagIsTheStoredOne() {
            let page = SettingsPage.of(Settings(swipeTagId: comfort.id), [gospel, comfort])
            XCTAssertEqual(comfort, page.swipeTag)
        }

        func testAStoredSwipeTagThatIsGoneOrTheArchiveShowsAsNone() {
            XCTAssertNil(SettingsPage.of(Settings(swipeTagId: "gone"), [gospel]).swipeTag)
            XCTAssertNil(SettingsPage.of(Settings(swipeTagId: archive.id), [gospel, archive]).swipeTag)
        }

        func testAChangeKeepsASettingStoredMeanwhileElsewhere() throws {
            let db = try newAppDatabase("settings-page-change")
            defer { db.close() }
            let parts = Storage.Parts(db, clock: { 1_000 })
            try parts.settings.save(Settings(haptics: false))
            let stored = try SettingsPage.change(parts) { settings in
                var next = settings
                next.developerMode = true
                return next
            }
            XCTAssertFalse(stored.haptics)
            XCTAssertTrue(try parts.settings.read().developerMode)
            XCTAssertFalse(try parts.settings.read().haptics)
        }
    }
#endif
