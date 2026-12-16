#if canImport(SQLite3) || canImport(WinSQLite3)
    import Core
    import XCTest

    /// The passage editor's tags, saved with its passage on real sqlite.
    final class TagChoiceSqliteTest: XCTestCase {
        private func open(_ name: String) throws -> Storage.Parts {
            Storage.Parts(try newAppDatabase(name), clock: { 5 })
        }

        func testANewPassageCarriesItsChosenTagsAndItsNewTagsAreMadeWithIt() throws {
            let parts = try open("tag-choice")
            let love = try parts.tags.save(Tag(id: "l", updatedAt: 0, name: "Love"))
            try parts.tags.save(Tag(id: "h", updatedAt: 0, name: "Hope"))
            let choice = TagChoice(chosenIds: ["l", "missing"], newNames: ["hope", "Prayer"])

            let added = try parts.inTransaction {
                try OnboardingStart.save(
                    parts, "eng-kjv", [ChosenPassage(try addr(42, 3, 16), "For God so loved")], now: 5,
                    tagIds: try choice.save(parts, selectedName: "Selected")
                )
            }

            let prayer = try XCTUnwrap(try parts.tags.all().first { $0.name == "Prayer" })
            XCTAssertEqual([[love.id, "h", prayer.id]], added.map(\.tagIds))
            XCTAssertEqual(["Love", "Hope", "Prayer"], try parts.tags.all().map(\.name))
        }

        func testArchivingMakesTheArchiveTagOnceAndTakingOutTakesOffEveryArchiveTag() throws {
            let parts = try open("tag-choice-archive")
            try parts.tags.save(Tag(id: "l", updatedAt: 0, name: "Love"))

            let archived = try parts.inTransaction {
                try TagChoice(chosenIds: ["l"], archive: true).save(parts, selectedName: "Selected", newId: { "made" })
            }
            XCTAssertEqual(["l", "made"], archived)
            XCTAssertEqual(Tag.archivedName, try parts.tags.get("made")?.name)
            XCTAssertEqual(
                archived,
                try parts.inTransaction {
                    try TagChoice(chosenIds: archived, archive: true).save(parts, selectedName: "Selected", newId: { "second" })
                }
            )

            try parts.tags.save(Tag(id: "other", updatedAt: 0, name: Tag.archivedName))
            let out = try parts.inTransaction {
                try TagChoice(chosenIds: ["l", "made", "other"], archive: false).save(parts, selectedName: "Selected")
            }
            XCTAssertEqual(["l"], out)
            XCTAssertEqual(
                ["l", "made"], try parts.inTransaction { try TagChoice(chosenIds: ["l", "made"]).save(parts, selectedName: "Selected") })
        }
    }
#endif
