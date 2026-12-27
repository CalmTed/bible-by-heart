#if canImport(SQLite3) || canImport(WinSQLite3)
    import Core
    import Foundation
    import XCTest

    /// Joining two passages in real sqlite.
    final class PassageJoinSqliteTest: XCTestCase {
        private let now: Int64 = 1_000

        private func open(_ name: String) throws -> Storage.Parts {
            let now = self.now
            return Storage.Parts(try newAppDatabase(name), clock: { now })
        }

        private func saveBoth(_ parts: Storage.Parts) throws {
            try parts.tags.save(Tag(id: "hope", updatedAt: 0, name: "Hope"))
            try parts.tags.save(Tag(id: "love", updatedAt: 0, name: "Love"))
            try parts.passages.save(
                try Passage(
                    id: "first", updatedAt: 0, createdAt: 0, translationId: "eng-kjv", address: try addr(42, 3, 16),
                    text: "For God so loved",
                    tagIds: ["hope"], level: .three, maxLevel: .three
                )
            )
            try parts.passages.save(
                try Passage(
                    id: "other", updatedAt: 0, createdAt: 0, translationId: "eng-kjv", address: try addr(42, 3, 17),
                    text: "For God sent not",
                    tagIds: ["love", "hope"]
                )
            )
            try parts.history.append(
                HistoryEntry(
                    id: "h1", createdAt: 500, sessionId: "s", passageId: "other", level: .l10,
                    tries: [TestTry(startedAt: 499, finishedAt: 500)], question: TestQuestion(), errorCount: 0
                )
            )
        }

        func testTwoPassagesBecomeANewOneAndBothAreArchivedWithTheirHistory() throws {
            let parts = try open("passage-join")
            try saveBoth(parts)

            let joined = try XCTUnwrap(try PassageJoin.join(parts, "first", "other", now: now, newId: { "new" }))

            XCTAssertEqual(joined, try parts.passages.get("new"))
            XCTAssertEqual(try addr(42, 3, 16, 3, 17), joined.address)
            XCTAssertEqual("For God so loved For God sent not", joined.text)
            XCTAssertEqual(.one, joined.level)
            XCTAssertEqual(["hope", "love"], joined.tagIds)
            let first = try XCTUnwrap(try parts.passages.get("first"))
            let archive = try XCTUnwrap(try parts.tags.all().first { $0.name == Tag.archivedName })
            let other = try XCTUnwrap(try parts.passages.get("other"))
            XCTAssertEqual(["hope", archive.id], first.tagIds)
            XCTAssertEqual("For God so loved", first.text)
            XCTAssertEqual(.three, first.level)
            XCTAssertEqual(["love", "hope", archive.id], other.tagIds)
            XCTAssertEqual("For God sent not", other.text)
            XCTAssertEqual(500, try parts.history.lastTrained(.current)["other"]?.at)
            XCTAssertNil(try parts.history.lastTrained(.current)["new"])
            // Archived by the join, the two join nothing again.
            XCTAssertNil(try PassageJoin.join(parts, "first", "other", now: now))
        }

        func testAPassageThatIsGoneOrTheSameOneJoinsNothing() throws {
            let parts = try open("passage-join-gone")
            try saveBoth(parts)
            try parts.passages.delete("other")

            XCTAssertNil(try PassageJoin.join(parts, "first", "other", now: now))
            XCTAssertNil(try PassageJoin.join(parts, "first", "first", now: now))
            XCTAssertEqual(["hope"], try parts.passages.get("first")?.tagIds)
            XCTAssertEqual([], try parts.tags.all().filter { $0.name == Tag.archivedName })
        }

        func testPassagesWhoseVersesDoNotFollowOneAnotherStayApart() throws {
            let parts = try open("passage-join-apart")
            try saveBoth(parts)
            var other = try XCTUnwrap(try parts.passages.get("other"))
            other.address = try addr(42, 3, 18)
            try parts.passages.save(other)

            XCTAssertNil(try PassageJoin.join(parts, "first", "other", now: now))
            XCTAssertEqual(["hope"], try parts.passages.get("first")?.tagIds)
            XCTAssertEqual(["love", "hope"], try parts.passages.get("other")?.tagIds)
        }
    }
#endif
