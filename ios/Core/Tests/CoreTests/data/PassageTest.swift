import Core
import XCTest

final class PassageTest: XCTestCase {
    private func passage(_ translationId: String?, _ text: String, ownText: Bool = false) throws -> Passage {
        try Passage(
            id: "p1", updatedAt: 0, createdAt: 0, translationId: translationId,
            address: try Address(book: 42, startChapter: 3, startVerse: 16), text: text, ownText: ownText
        )
    }

    func testAnEsvPassageWithTextOfItsOwnIsRefused() {
        XCTAssertThrowsError(try passage("esv", "For God so loved the world"))
    }

    func testAnEsvVerseTypedByHandIsOwnTextAndKeepsItsText() throws {
        XCTAssertEqual("For God so loved the world", try passage("esv", "For God so loved the world", ownText: true).text)
    }

    func testOnlyAnEsvPassageCanBeOwnTextOfItsTranslation() {
        XCTAssertThrowsError(try passage("ukr-turk", "Бо так полюбив", ownText: true))
    }

    func testAnEsvPassageWithoutTextAndOtherPassagesWithTextAreAccepted() throws {
        XCTAssertEqual("", try passage("esv", "").text)
        XCTAssertEqual("Бо так полюбив", try passage("ukr-turk", "Бо так полюбив").text)
        XCTAssertEqual("Моє", try passage(nil, "Моє").text)
    }
}
