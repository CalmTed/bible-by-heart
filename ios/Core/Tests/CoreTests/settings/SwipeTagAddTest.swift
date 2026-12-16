#if canImport(SQLite3) || canImport(WinSQLite3)
    @testable import Core
    import XCTest

    final class SwipeTagAddTest: XCTestCase {
        private let gospel = Tag(id: "t1", updatedAt: 1, name: "Gospel")
        private let archive = Tag(id: "a", updatedAt: 1, name: Tag.archivedName)

        func testANewNameMakesATagOfItsOwn() {
            let made = SwipeTagAdd.made([gospel], "  Hope  ", selectedName: "Selected") { "t2" }
            XCTAssertEqual(SwipeTagAdd.Made(id: "t2", tag: Tag(id: "t2", updatedAt: 0, name: "Hope")), made)
        }

        func testASavedTagOfTheSameNameInAnyCaseIsUsedInstead() {
            let made = SwipeTagAdd.made([gospel], "GOSPEL", selectedName: "Selected") { "unused" }
            XCTAssertEqual(SwipeTagAdd.Made(id: gospel.id, tag: nil), made)
        }

        func testADeletedTagOfTheSameNameIsNotUsed() {
            var deleted = gospel
            deleted.deleted = true
            let made = SwipeTagAdd.made([deleted], "Gospel", selectedName: "Selected") { "t2" }
            XCTAssertEqual("t2", made?.id)
        }

        func testTheArchiveAndABlankNameMakeNothing() {
            XCTAssertNil(SwipeTagAdd.made([archive], "   ", selectedName: "Selected") { "t2" })
            XCTAssertNil(SwipeTagAdd.made([archive], Tag.archivedName, selectedName: "Selected") { "t2" })
        }

        func testALongNameIsCutToTheTagNameLimit() {
            let made = SwipeTagAdd.made([], String(repeating: "x", count: TagChoice.maxName + 5), selectedName: "Selected") { "t2" }
            XCTAssertEqual(TagChoice.maxName, made?.tag?.name.count)
        }

        func testAddingSavesTheTagAndSetsItAsTheSwipeTag() throws {
            let db = try newAppDatabase("swipe-tag-add")
            defer { db.close() }
            let parts = Storage.Parts(db, clock: { 1_000 })
            XCTAssertTrue(try SwipeTagAdd.add(parts, "Hope", selectedName: "Selected") { "t2" })
            XCTAssertEqual(["Hope"], try parts.tags.all().map(\.name))
            XCTAssertEqual("t2", try parts.settings.read().swipeTagId)
            XCTAssertFalse(try SwipeTagAdd.add(parts, "  ", selectedName: "Selected") { "t3" })
        }
    }
#endif
