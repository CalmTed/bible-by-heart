import XCTest

@testable import Core

final class TagPageTest: XCTestCase {
    private func passage(_ id: String, _ tags: [String]) throws -> Passage {
        try Passage(
            id: id, updatedAt: 0, createdAt: 0, translationId: nil, address: Address(book: 0, startChapter: 1, startVerse: 1), text: "",
            tagIds: tags)
    }

    func testListsTagsByNameWithTheirPassageCountAndNoArchive() throws {
        let tags = [
            Tag(id: "b", updatedAt: 0, name: "Zeal"),
            Tag(id: "a", updatedAt: 0, name: "anger"),
            Tag(id: "x", updatedAt: 0, name: Tag.archivedName),
            Tag(id: "d", updatedAt: 0, deleted: true, name: "Old"),
        ]
        let passages = [try passage("1", ["a", "b"]), try passage("2", ["b"])]
        XCTAssertEqual(
            [TagsPage.Line(id: "a", name: "anger", passages: 1), TagsPage.Line(id: "b", name: "Zeal", passages: 2)],
            TagsPage.of(tags, passages).tags
        )
    }

    func testNoTagsGivesAnEmptyPage() {
        XCTAssertEqual([], TagsPage.of([], []).tags)
    }
}
