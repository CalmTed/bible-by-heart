#if canImport(SQLite3) || canImport(WinSQLite3)
    import Core
    import Foundation
    import XCTest

    /// The passage list read from and written to real sqlite.
    final class PassageListSqliteTest: XCTestCase {
        private let clock = TestClock()
        private func john316() throws -> Address { try addr(42, 3, 16) }
        private func genesis11() throws -> Address { try addr(0, 1, 1) }

        private func open(_ name: String) throws -> Storage.Parts {
            let clock = self.clock
            return Storage.Parts(try newAppDatabase(name), clock: { clock.now })
        }

        private func passage(
            _ id: String, _ address: Address, _ translationId: String? = "eng-kjv", text: String, tagIds: [String] = []
        ) throws -> Passage {
            try Passage(id: id, updatedAt: 0, createdAt: 0, translationId: translationId, address: address, text: text, tagIds: tagIds)
        }

        private func load(_ parts: Storage.Parts) throws -> SavedPassages {
            try PassageList.load(parts, interfaceLanguage: .english, selectedName: "Selected", zone: .current)
        }

        func testTheListReadsSavedPassagesWithTheirTagsAndKeptTextAndLeavesDeletedOnesOut() throws {
            let parts = try open("passage-list-load")
            try parts.tags.save(Tag(id: "hope", updatedAt: 0, name: "Hope"))
            try parts.passages.save(try passage("john", try john316(), TranslationText.esv, text: "", tagIds: ["hope"]))
            try parts.passages.save(try passage("genesis", try genesis11(), text: "In the beginning"))
            try parts.passages.save(try passage("gone", try genesis11(), text: "x"))
            try parts.passages.delete("gone")
            try parts.passageTexts.keep(TranslationText.esv, try john316(), "For God so loved the world")

            let listed = try load(parts).passages

            XCTAssertEqual(["genesis", "john"], listed.map(\.id))
            XCTAssertEqual("For God so loved the world", listed[1].text)
            XCTAssertEqual(["Hope"], listed[1].tagNames)
            XCTAssertEqual("In the beginning", listed[0].text)
        }

        func testTheListReadsTheLastTrainingFromTheHistoryAndTheChosenOrderFromTheSettings() throws {
            let parts = try open("passage-list-order")
            try parts.passages.save(try passage("genesis", try genesis11(), text: "In the beginning"))
            try parts.passages.save(try passage("john", try john316(), text: "For God"))
            func trained(_ id: String, _ at: Int64) throws {
                try parts.history.append(
                    HistoryEntry(
                        id: id, createdAt: at, sessionId: "s", passageId: "genesis", level: .l10,
                        tries: [TestTry(startedAt: at - 1, finishedAt: at)], question: TestQuestion(), errorCount: 0
                    )
                )
            }
            try trained("h1", 500)
            try trained("h2", 900)
            try trained("h3", 700)

            let first = try load(parts)
            XCTAssertEqual(.address, first.order)
            XCTAssertEqual(900, first.passages.first { $0.id == "genesis" }?.trained?.at)
            XCTAssertNil(try XCTUnwrap(first.passages.first { $0.id == "john" }).trained)

            try PassageList.chooseOrder(parts, .oldestTrained)
            XCTAssertEqual(.oldestTrained, try load(parts).order)
        }

        func testTheWholeTextChoiceIsStoredAndAPassageThatIsGoneStaysGone() throws {
            let parts = try open("passage-list-whole")
            try parts.passages.save(try passage("genesis", try genesis11(), text: "In the beginning"))
            clock.now += 1
            try PassageList.showWholeText(parts, "genesis", true)
            let stored = try parts.passages.get("genesis")
            XCTAssertEqual(true, stored?.collapsed)
            XCTAssertEqual(clock.now, stored?.updatedAt)

            try PassageList.showWholeText(parts, "genesis", false)
            XCTAssertEqual(false, try parts.passages.get("genesis")?.collapsed)

            try parts.passages.delete("genesis")
            try PassageList.showWholeText(parts, "genesis", true)
            XCTAssertNil(try parts.passages.get("genesis"))
        }

        func testTheListHidesArchivedPassagesUntilAStoredFilterShowsThem() throws {
            let parts = try open("passage-list-filter")
            try parts.tags.save(Tag(id: "archive", updatedAt: 0, name: Tag.archivedName))
            try parts.passages.save(try passage("old", try genesis11(), text: "x", tagIds: ["archive"]))
            let first = try load(parts)
            XCTAssertEqual(PassageFilter(), first.filter)
            XCTAssertTrue(first.choices.archived)
            XCTAssertEqual([], PassageList.show(first.passages, first.filter, "").shown)

            let shown = PassageFilter(levels: try LevelRange(.one, .three), hideArchived: false)
            try PassageList.chooseFilter(parts, shown)
            let again = try load(parts)
            XCTAssertEqual(shown, again.filter)
            XCTAssertEqual(["old"], PassageList.show(again.passages, again.filter, "").shown.map(\.id))
        }

        func testASwipeTagIsPutOnAndTakenOffAndATagThatIsGoneIsNotPutOn() throws {
            let parts = try open("passage-list-tag")
            try parts.tags.save(Tag(id: "hope", updatedAt: 0, name: "Hope"))
            try parts.passages.save(try passage("john", try john316(), text: "For God"))
            try PassageList.change(parts, "john", .tagged(tagId: "hope", on: true))
            XCTAssertEqual(["hope"], try parts.passages.get("john")?.tagIds)
            try PassageList.change(parts, "john", .tagged(tagId: "hope", on: true))
            XCTAssertEqual(["hope"], try parts.passages.get("john")?.tagIds)
            try PassageList.change(parts, "john", .tagged(tagId: "hope", on: false))
            XCTAssertEqual([], try parts.passages.get("john")?.tagIds)

            try parts.tags.delete("hope")
            try PassageList.change(parts, "john", .tagged(tagId: "hope", on: true))
            XCTAssertEqual([], try parts.passages.get("john")?.tagIds)
        }

        func testArchivingMakesTheArchiveTagOnceAndUnarchivingTakesOffEveryArchiveTag() throws {
            let parts = try open("passage-list-archive")
            try parts.passages.save(try passage("john", try john316(), text: "For God"))
            try parts.passages.save(try passage("genesis", try genesis11(), text: "In the beginning"))
            try PassageList.change(parts, "john", .archived(on: true))
            try PassageList.change(parts, "genesis", .archived(on: true))
            let tags = try parts.tags.all()
            XCTAssertEqual(1, tags.count)
            let archive = try XCTUnwrap(tags.first)
            XCTAssertEqual(Tag.archivedName, archive.name)
            XCTAssertEqual([archive.id], try parts.passages.get("john")?.tagIds)
            XCTAssertEqual([archive.id], try parts.passages.get("genesis")?.tagIds)
            XCTAssertTrue(try load(parts).passages.allSatisfy(\.archived))

            try parts.tags.save(Tag(id: "second", updatedAt: 0, name: Tag.archivedName))
            var john = try XCTUnwrap(try parts.passages.get("john"))
            john.tagIds = [archive.id, "second"]
            try parts.passages.save(john)
            try PassageList.change(parts, "john", .archived(on: false))
            XCTAssertEqual([], try parts.passages.get("john")?.tagIds)
        }

        func testADeletedPassageLeavesATombstoneAndIsNotListed() throws {
            let parts = try open("passage-list-remove")
            try parts.passages.save(try passage("john", try john316(), text: "For God"))
            try PassageList.change(parts, "john", .removed)
            XCTAssertNil(try parts.passages.get("john"))
            XCTAssertEqual([], try load(parts).passages)
            try PassageList.change(parts, "john", .archived(on: true))
            XCTAssertNil(try parts.passages.get("john"))
            XCTAssertEqual([], try parts.tags.all())
        }

        func testTheListReadsTheChosenSwipeTag() throws {
            let parts = try open("passage-list-swipe-tag")
            try parts.tags.save(Tag(id: "hope", updatedAt: 0, name: "Hope"))
            XCTAssertNil(try load(parts).swipeTag)
            var settings = try parts.settings.read()
            settings.swipeTagId = "hope"
            try parts.settings.save(settings)
            XCTAssertEqual("Hope", try load(parts).swipeTag?.name)
        }
    }
#endif
