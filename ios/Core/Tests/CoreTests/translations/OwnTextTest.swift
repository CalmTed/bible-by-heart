import Core
import XCTest

final class OwnTextTest: XCTestCase {
    /// Every chapter's highest verse, book by book, so two numberings compare as one value.
    private func verses(_ numbering: Numbering) -> [[Int]] {
        (0..<Address.bookCount).map { book in
            numbering.chapterCount(book) == 0 ? [] : (1...numbering.chapterCount(book)).map { numbering.lastVerse(book, $0) }
        }
    }

    func testOwnTextIsStoredWithNoTranslationAndEveryTranslationWithItsOwn() {
        XCTAssertNil(OwnText.storedId(OwnText.id))
        XCTAssertEqual(ShippedTranslations.kjv, OwnText.storedId(ShippedTranslations.kjv))
    }

    func testOwnTextNamesItsBooksInTheInterfacesLanguageAndATranslationInItsOwn() {
        XCTAssertEqual(.ukrainian, OwnText.language(OwnText.id, .ukrainian))
        XCTAssertEqual(.english, OwnText.language(OwnText.id, .english))
        XCTAssertEqual(.russian, OwnText.language(ShippedTranslations.synodal, .english))
        XCTAssertNil(OwnText.language("gone", .english))
    }

    func testOwnTextIsNumberedAsTurkoniakInUkrainianAndAsTheKjvOtherwise() {
        let turkoniak = verses(Numbering.of(ShippedTranslations.turkoniak))
        let kjv = verses(Numbering.kjv)
        // The two numberings differ somewhere, so the language really picks one of them.
        XCTAssertNotEqual(turkoniak, kjv)
        XCTAssertEqual(turkoniak, verses(OwnText.numbering(OwnText.id, .ukrainian)))
        XCTAssertEqual(kjv, verses(OwnText.numbering(OwnText.id, .english)))
        XCTAssertEqual(kjv, verses(OwnText.numbering(ShippedTranslations.kjv, .ukrainian)))
    }
}
