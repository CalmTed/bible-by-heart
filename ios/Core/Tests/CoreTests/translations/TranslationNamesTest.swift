import Core
import XCTest

final class TranslationNamesTest: XCTestCase {
    func testOwnTextIsTypedAndAShippedTranslationIsFetched() {
        XCTAssertTrue(TranslationNames.typed(OwnText.id))
        XCTAssertFalse(TranslationNames.typed(ShippedTranslations.kjv))
    }

    func testAShippedTranslationKeepsItsOwnNameAndLanguage() {
        XCTAssertEqual("KJV", TranslationNames.of(ShippedTranslations.kjv))
        XCTAssertEqual(.english, TranslationNames.language(ShippedTranslations.kjv, .ukrainian))
    }

    func testOwnTextHasNoNameHereAndTakesTheInterfacesLanguage() {
        XCTAssertNil(TranslationNames.of(OwnText.id))
        XCTAssertEqual(.ukrainian, TranslationNames.language(OwnText.id, .ukrainian))
    }

    func testAnUnknownIdHasNoNameAndTakesTheInterfacesLanguage() {
        XCTAssertNil(TranslationNames.of("gone"))
        XCTAssertEqual(.english, TranslationNames.language("gone", .english))
        XCTAssertEqual(.ukrainian, TranslationNames.language(nil, .ukrainian))
    }

    func testATitleIsWrittenInTheLanguageOfItsTranslation() throws {
        let john316 = try addr(42, 3, 16)
        XCTAssertEqual(john316.format(.english), TranslationNames.title(john316, ShippedTranslations.kjv, .ukrainian))
        XCTAssertEqual(john316.format(.ukrainian), TranslationNames.title(john316, nil, .ukrainian))
    }
}
