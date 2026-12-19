import Core
import XCTest

final class PassageJoinTest: XCTestCase {
    private func listed(
        _ id: String, _ address: Address, archived: Bool = false, translationId: String? = "eng-kjv", text: String? = nil
    ) -> ListedPassage {
        ListedPassage(
            id: id, address: address, title: id, interfaceTitle: id, text: text ?? id, tagNames: [], tagIds: [],
            archived: archived, translationId: translationId, wholeText: false, level: .one, maxLevel: .one,
            createdAt: 1, trainedAt: nil
        )
    }

    private func john() throws -> ListedPassage { listed("john", try addr(42, 3, 16, 3, 18)) }

    private func choices(_ others: ListedPassage...) throws -> [String] {
        PassageJoin.choices("john", [try john()] + others).map(\.id)
    }

    func testAPassageIsJoinedOnlyWithTheOnesRightBeforeAndAfterItInTheListsOrder() throws {
        let after = listed("after", try addr(42, 3, 19))
        let before = listed("before", try addr(42, 3, 14, 3, 15))
        let gap = listed("gap", try addr(42, 3, 20))
        let shared = listed("shared", try addr(42, 3, 18, 3, 19))
        let otherBook = listed("luke", try addr(41, 3, 19))

        XCTAssertEqual(["after", "before"], try choices(after, gap, shared, otherBook, before))
    }

    func testAPassageWithNoNeighborHasNothingToJoin() throws {
        XCTAssertEqual([], try choices(listed("gap", try addr(42, 3, 20)), listed("same", try addr(42, 3, 16, 3, 18))))
        XCTAssertEqual([], PassageJoin.choices("gone", [try john()]))
    }

    func testAnArchivedNeighborAndOneInAnotherTranslationAreNotOffered() throws {
        let archived = listed("archived", try addr(42, 3, 19), archived: true)
        let other = listed("ukrainian", try addr(42, 3, 19), translationId: "ukr-ogi")
        let own = listed("own", try addr(42, 3, 19), translationId: nil)

        XCTAssertEqual([], try choices(archived, other, own))
    }

    func testAnArchivedPassageAndOneWithNoTextHaveNothingToJoin() throws {
        let after = listed("after", try addr(42, 3, 19))
        var archivedJohn = try john()
        archivedJohn.archived = true
        XCTAssertEqual([], PassageJoin.choices("john", [archivedJohn, after]))
        var bare = after
        bare.text = ""
        XCTAssertEqual([], try choices(bare))
        // The ESV's text is fetched for the new address, so a passage without it here joins all the same.
        let esv = [try john(), after].map { passage -> ListedPassage in
            var esv = passage
            esv.translationId = TranslationText.esv
            esv.text = ""
            return esv
        }
        XCTAssertEqual(["after"], PassageJoin.choices("john", esv).map(\.id))
    }

    func testALevelThatWaitedStillWaitsOnTheJoinedPassage() throws {
        func at(_ verse: Int, _ level: PassageLevel, waits: Bool) throws -> Passage {
            var made = try passage("v\(verse)", try addr(42, 3, verse), level, .three, [], [:], nil)
            made.levelUpAvailable = waits
            return made
        }
        func waits(_ first: Passage, _ other: Passage) throws -> Bool {
            try PassageJoin.joined(first, other, archiveTagIds: [], id: "new", now: 1).levelUpAvailable
        }
        XCTAssertTrue(try waits(try at(16, .two, waits: true), try at(17, .two, waits: true)))
        XCTAssertTrue(try waits(try at(16, .two, waits: true), try at(17, .three, waits: false)))
        XCTAssertFalse(try waits(try at(16, .two, waits: false), try at(17, .two, waits: true)), "stepped below by hand")
        XCTAssertFalse(try waits(try at(16, .three, waits: false), try at(17, .three, waits: false)))
    }

    private func passage(
        _ id: String, _ address: Address, _ level: PassageLevel, _ maxLevel: PassageLevel, _ tagIds: [String],
        _ reached: [PassageLevel: Int64], _ every: Int?, translationId: String = "eng-kjv", text: String? = nil
    ) throws -> Passage {
        try Passage(
            id: id, updatedAt: 5, createdAt: 5, translationId: translationId, address: address, text: text ?? id, tagIds: tagIds,
            level: level, maxLevel: maxLevel, levelReachedAt: reached, repeatEveryDays: every
        )
    }

    func testTheJoinedPassageHasBothTextsInBibleOrderTheTagsOfBothAndTheLowerLevel() throws {
        let later = try passage(
            "And this", try addr(42, 3, 19), .two, .four, ["hope", "faith"], [.one: 10, .two: 20, .three: 30, .four: 40], 7
        )
        let earlier = try passage(
            "For God", try addr(42, 3, 16, 3, 18), .three, .three, ["faith", "love"], [.one: 11, .two: 12, .three: 13], 3)

        let joined = try PassageJoin.joined(later, earlier, archiveTagIds: ["archive"], id: "new", now: 100)

        XCTAssertEqual("new", joined.id)
        XCTAssertEqual(100, joined.createdAt)
        XCTAssertEqual(try addr(42, 3, 16, 3, 19), joined.address)
        XCTAssertEqual("For God And this", joined.text)
        XCTAssertEqual(["hope", "faith", "love"], joined.tagIds)
        XCTAssertEqual(.two, joined.level)
        XCTAssertEqual(.three, joined.maxLevel)
        XCTAssertEqual([.one: 11, .two: 20, .three: 30], joined.levelReachedAt)
        XCTAssertEqual(3, joined.repeatEveryDays)
    }

    func testAJoinedEsvPassageKeepsNoText() throws {
        func esv(_ id: String, _ verse: Int) throws -> Passage {
            try passage(id, try addr(42, 3, verse), .one, .one, [], [:], nil, translationId: TranslationText.esv, text: "")
        }

        XCTAssertEqual("", try PassageJoin.joined(try esv("a", 16), try esv("b", 17), archiveTagIds: [], id: "new", now: 100).text)
    }

    func testTheArchiveTagsAreKnownByTheirName() {
        let tags = [
            Tag(id: "a", updatedAt: 0, name: Tag.archivedName), Tag(id: "h", updatedAt: 0, name: "Hope"),
            Tag(id: "b", updatedAt: 0, name: Tag.archivedName),
        ]

        XCTAssertEqual(["a", "b"], PassageJoin.archiveTagIds(tags))
    }

    func testARowShowsTheStartOfALongTextCutAtAWord() {
        XCTAssertEqual("For God so loved the world", PassageJoin.preview("  For God so\nloved the world "))
        let long = "For God so loved the world, that he gave his only begotten Son, that whosoever believeth"
        XCTAssertEqual("For God so loved the world, that he gave his only begotten…", PassageJoin.preview(long))
    }
}
