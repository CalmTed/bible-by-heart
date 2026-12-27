import Core
import XCTest

final class SharedOwnTextTest: XCTestCase {
    func testASharedVerseIsTheOwnTextOfAShippedTranslation() {
        XCTAssertEqual("In the beginning", sharedOwnText(ShippedTranslations.kjv, "In the beginning"))
    }

    func testAnEsvVerseIsKeptAsOwnTextToo() {
        XCTAssertEqual("In the beginning", sharedOwnText(TranslationText.esv, "In the beginning"))
    }

    func testAShareWithoutAVerseGivesNoOwnText() {
        XCTAssertNil(sharedOwnText(ShippedTranslations.turkoniak, "   "))
        XCTAssertNil(sharedOwnText(ShippedTranslations.turkoniak, ""))
    }

    func testOwnTextIsKeptForOwnTextPassages() {
        XCTAssertEqual("Слово", sharedOwnText(OwnText.id, "Слово"))
    }
}
