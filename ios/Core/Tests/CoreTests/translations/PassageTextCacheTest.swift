#if canImport(SQLite3) || canImport(WinSQLite3)
    import Core
    import XCTest

    /// Kept passage text on real sqlite, ESV within its limit.
    final class PassageTextCacheTest: XCTestCase {
        private let clock = TestClock()

        private func passage(_ id: String, _ address: Address, _ tagIds: [String] = []) throws -> Passage {
            try Passage(id: id, updatedAt: 0, createdAt: 0, translationId: "esv", address: address, text: "", tagIds: tagIds)
        }

        private func newParts(_ name: String) throws -> Storage.Parts {
            Storage.Parts(try newAppDatabase(name), clock: { [clock] in clock.now })
        }

        func testEsvTextMakesRoomOnlyByDroppingTextNoPassageInUseNeeds() throws {
            let matthew1to13 = try addr(39, 1, 1, 13, 58)
            let john3 = try addr(42, 3, 1, 3, 36)
            let luke2to11 = try addr(41, 2, 1, 2, 11)
            let romans828 = try addr(44, 8, 28)
            let parts = try newParts("passage-text-cache")
            let cache = PassageTextCache(parts)
            _ = try parts.tags.save(Tag(id: "archive", updatedAt: 0, name: Tag.archivedName))
            _ = try parts.tags.save(Tag(id: "hope", updatedAt: 0, name: "Hope"))
            _ = try parts.passages.save(try passage("luke", luke2to11, ["hope", "archive"]))
            _ = try parts.passages.save(try passage("john-archived", john3, ["archive"]))
            _ = try parts.passages.save(try passage("john", john3))
            _ = try parts.passages.save(try passage("matthew", matthew1to13, ["hope"]))
            _ = try parts.passages.save(try passage("romans-28", romans828))
            _ = try parts.passages.save(try passage("romans", try addr(44, 8, 1, 8, 39)))
            for address in [luke2to11, john3, matthew1to13] {
                clock.now += 1
                try cache.keep("esv", address, "text of \(address)")
            }

            try cache.keep("esv", romans828, "And we know")
            try cache.keep("esv", try addr(44, 8, 1, 8, 39), "There is therefore now no condemnation")

            XCTAssertEqual([john3, matthew1to13, romans828], try parts.passageTexts.kept("esv"))
            XCTAssertNil(try cache.get("esv", luke2to11))
            XCTAssertEqual("And we know", try cache.get("esv", romans828))
        }

        func testTextOfOtherTranslationsIsKeptWithoutALimit() throws {
            let parts = try newParts("passage-text-cache-other")
            let cache = PassageTextCache(parts)
            let matthew = try addr(39, 1, 1, 28, 20)
            _ = try parts.passages.save(try passage("matthew", matthew))

            try cache.keep("ukr-turk", matthew, "Родовід Ісуса Христа")
            try cache.keep("esv", matthew, "The book of the genealogy")

            XCTAssertEqual("Родовід Ісуса Христа", try cache.get("ukr-turk", matthew))
            XCTAssertNil(try cache.get("esv", matthew))
        }

        func testEsvTextIsKeptOnlyForTheAddressOfASavedPassage() throws {
            let john3 = try addr(42, 3, 1, 3, 36)
            let parts = try newParts("passage-text-cache-saved")
            let cache = PassageTextCache(parts)
            _ = try parts.passages.save(try passage("john", john3))

            try cache.keep("esv", try addr(42, 3, 16), "For God so loved the world")
            try cache.keep("esv", john3, "text of John 3")

            XCTAssertNil(try cache.get("esv", try addr(42, 3, 16)))
            XCTAssertEqual([john3], try parts.passageTexts.kept("esv"))
        }

        func testKeptEsvTextThatNoSavedPassageUsesIsDroppedWhenEsvTextIsKept() throws {
            let john3 = try addr(42, 3, 1, 3, 36)
            let luke2to11 = try addr(41, 2, 1, 2, 11)
            let parts = try newParts("passage-text-cache-unused")
            let cache = PassageTextCache(parts)
            _ = try parts.passages.save(try passage("john", john3))
            _ = try parts.passages.save(try passage("john-again", john3))
            _ = try parts.passages.save(try passage("luke", luke2to11))
            try cache.keep("esv", john3, "text of John 3")
            try cache.keep("esv", luke2to11, "text of Luke 2")

            _ = try parts.passages.delete("john")
            _ = try parts.passages.delete("luke")
            try cache.keep("esv", try addr(44, 8, 28), "And we know")

            XCTAssertEqual([john3], try parts.passageTexts.kept("esv"))
        }

        func testOwnEsvTextFitsTheLimitAndDropsTheFetchedTextAtItsAddress() throws {
            let john3 = try addr(42, 3, 1, 3, 36)
            let parts = try newParts("passage-text-cache-own")
            let cache = PassageTextCache(parts)
            _ = try parts.passages.save(try passage("john", john3))
            try cache.keep("esv", john3, "text of John 3")

            XCTAssertTrue(try cache.keepOwnText("john", john3))
            XCTAssertNil(try cache.get("esv", john3))
            XCTAssertFalse(try cache.keepOwnText(nil, try addr(64, 1, 1, 1, 13)), "past half of Jude")
        }
    }
#endif
