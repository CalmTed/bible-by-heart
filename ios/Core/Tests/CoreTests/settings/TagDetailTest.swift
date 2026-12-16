#if canImport(SQLite3) || canImport(WinSQLite3)
    @testable import Core
    import XCTest

    final class TagDetailTest: XCTestCase {
        private let tag = Tag(id: "t1", updatedAt: 0, name: "Faith")

        private func passage(_ id: String, _ book: Int, _ chapter: Int, _ verse: Int, _ tags: [String] = [], deleted: Bool = false) throws
            -> Passage
        {
            try Passage(
                id: id, updatedAt: 0, deleted: deleted, createdAt: 0, translationId: nil,
                address: Address(book: book, startChapter: chapter, startVerse: verse), text: "", tagIds: tags)
        }

        func testTaggedPassagesComeFirstThenByAddress() throws {
            let detail = TagDetail.of(
                tag, [try passage("a", 0, 1, 1), try passage("b", 0, 2, 1, ["t1"]), try passage("c", 0, 1, 2, ["t1"])], [])
            XCTAssertEqual(["c", "b", "a"], detail.passages.map(\.id))
            XCTAssertEqual([true, true, false], detail.passages.map(\.tagged))
        }

        func testDeletedPassagesAreNotListed() throws {
            XCTAssertTrue(TagDetail.of(tag, [try passage("a", 0, 1, 1, ["t1"], deleted: true)], []).passages.isEmpty)
        }

        func testModesShowIncludeOrLeaveOut() {
            let including = TrainMode(id: "m1", updatedAt: 0, name: "Mine", includeTagIds: ["t1"])
            let leaving = TrainMode(id: "m2", updatedAt: 0, name: "Rest", excludeTagIds: ["t1"])
            let unrelated = TrainMode(id: "m3", updatedAt: 0, name: "Other", includeTagIds: ["t9"])
            let deleted = TrainMode(id: "m4", updatedAt: 0, deleted: true, name: "Gone", includeTagIds: ["t1"])
            XCTAssertEqual(
                [TagDetail.ModeUse(id: "m1", name: "Mine", include: true), TagDetail.ModeUse(id: "m2", name: "Rest", include: false)],
                TagDetail.of(tag, [], [including, leaving, unrelated, deleted]).modes
            )
        }

        func testNoPassagesAndNoModesWhenNothingUsesTheTag() {
            let detail = TagDetail.of(tag, [], [])
            XCTAssertTrue(detail.passages.isEmpty)
            XCTAssertTrue(detail.modes.isEmpty)
        }

        func testSettingTheTagPutsItOnOnceAndTakesItOff() throws {
            let db = try newAppDatabase("tag-detail")
            defer { db.close() }
            let parts = Storage.Parts(db, clock: { 1_000 })
            _ = try parts.tags.save(tag)
            _ = try parts.passages.save(try passage("p", 42, 3, 16, ["t2"]))
            XCTAssertTrue(try TagDetail.setTagged(parts, "t1", "p", on: true))
            XCTAssertTrue(try TagDetail.setTagged(parts, "t1", "p", on: true))
            XCTAssertEqual(["t2", "t1"], try parts.passages.get("p")?.tagIds)
            XCTAssertEqual([true], try TagDetail.load(parts, "t1", selectedName: "Selected")?.passages.map(\.tagged))
            XCTAssertTrue(try TagDetail.setTagged(parts, "t1", "p", on: false))
            XCTAssertEqual(["t2"], try parts.passages.get("p")?.tagIds)
            XCTAssertFalse(try TagDetail.setTagged(parts, "t1", "gone", on: true))
            XCTAssertNil(try TagDetail.load(parts, "gone", selectedName: "Selected"))
        }
    }
#endif
