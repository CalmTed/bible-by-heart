import Core
import XCTest

final class LiveTagsTest: XCTestCase {
    private let gospel = Tag(id: "g", updatedAt: 1, name: "Gospel")
    private let love = Tag(id: "l", updatedAt: 1, name: "Love")
    private let hello = Tag(id: "h", updatedAt: 1, name: "hello")
    private let selected = Tag(id: "s", updatedAt: 1, name: "Selected")
    private let archive = Tag(id: "a", updatedAt: 1, name: Tag.archivedName)
    private let gone = Tag(id: "x", updatedAt: 1, deleted: true, name: "Gone")

    private func passage(_ id: String, _ tagIds: [String], deleted: Bool = false) throws -> Passage {
        try Passage(
            id: id, updatedAt: 1, deleted: deleted, createdAt: 1, translationId: nil,
            address: try Address(book: 42, startChapter: 3, startVerse: 16), text: "", tagIds: tagIds
        )
    }

    func testATagLivesWhileALivePassageCarriesItAndTheSwipeTagAlways() throws {
        let saved = [gospel, archive, love, hello, selected, gone]
        let passages = [try passage("p1", ["l", "a"]), try passage("p2", []), try passage("p3", ["g", "x"], deleted: true)]
        XCTAssertEqual([archive, love], LiveTags.of(saved, passages: passages, swipeTagId: nil))
        XCTAssertEqual([archive, love, selected], LiveTags.of(saved, passages: passages, swipeTagId: "s"))
        XCTAssertEqual([], LiveTags.of(saved, passages: [], swipeTagId: "x"))
    }
}
