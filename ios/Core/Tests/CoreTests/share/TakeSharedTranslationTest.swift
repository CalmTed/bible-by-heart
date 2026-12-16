import Core
import XCTest

final class TakeSharedTranslationTest: XCTestCase {
    private let ogienko = "ukr-ogi"

    private func take(_ text: String, _ known: [KnownTranslation] = KnownTranslation.shipped) -> SharedStamp {
        takeSharedTranslation(text, known)
    }

    func testReadsAndRemovesACodeClosingTheReferenceLine() {
        XCTAssertEqual(SharedStamp(text: "John 3:16 ", translationId: TranslationText.esv), take("John 3:16 ESV"))
    }

    func testTakesTheRegisteredMarkWithTheCode() {
        XCTAssertEqual("John 3:16 ", take("John 3:16 ESV®").text)
    }

    func testReadsACodeOpeningTheTextInFrontOfASeparator() {
        XCTAssertEqual(SharedStamp(text: ": In the beginning", translationId: TranslationText.esv), take("ESV: In the beginning"))
        XCTAssertEqual(TranslationText.esv, take("ESV [1] In the beginning").translationId)
    }

    func testReadsACodeSittingAloneOnItsOwnLine() {
        XCTAssertEqual(TranslationText.esv, take("ESV\nIn the beginning").translationId)
    }

    func testReadsATranslatorNamedInBracketsWithTheBrackets() {
        XCTAssertEqual(SharedStamp(text: "Лк 2:22: \"текст\" ", translationId: ogienko), take("Лк 2:22: \"текст\" (Огієнко)"))
    }

    func testReadsATranslationNamedInFullFromTheCatalogue() {
        XCTAssertEqual(ShippedTranslations.turkoniak, take("Пс 23:1 Переклад Турконяка").translationId)
    }

    func testRecognisesTheSynodal() {
        XCTAssertEqual(
            SharedStamp(text: "Иоанна 3:16 ", translationId: ShippedTranslations.synodal),
            take("Иоанна 3:16 Синодальный перевод")
        )
        XCTAssertEqual(ShippedTranslations.synodal, take("Иоанна 3:16 (Синодальный)").translationId)
    }

    func testRemovesATranslationTheAppHasNoTextForAndNamesNone() {
        XCTAssertEqual(SharedStamp(text: "John 3:16 ", translationId: nil), take("John 3:16 NIV"))
    }

    func testNamesNoTranslationWhenThePersonDoesNotHaveThatSource() {
        let withoutEsv = KnownTranslation.shipped.filter { $0.id != TranslationText.esv }
        XCTAssertEqual(SharedStamp(text: "John 3:16 ", translationId: nil), take("John 3:16 ESV", withoutEsv))
    }

    func testKeepsAnAllCapsWordThatIsPartOfTheVerse() {
        let verse = "The LORD is my shepherd"
        XCTAssertEqual(verse, take(verse).text)
        XCTAssertEqual("I AM has sent me", take("I AM has sent me").text)
    }

    func testKeepsACodeThatIsNotStandingApartFromTheVerse() {
        let verse = "cast the NET on the right side"
        XCTAssertEqual(verse, take(verse).text)
    }

    func testKeepsACodeThatOnlyLooksLikeOneBecauseOfItsCase() {
        let verse = "he cast the net on the right side"
        XCTAssertEqual(verse, take(verse).text)
    }

    func testDoesNotCutInsideALongerWord() {
        XCTAssertEqual("WEBSITE", take("WEBSITE").text)
    }

    func testTakesAnAliasAndTheFullNameItSitsInsideOnlyOnce() {
        XCTAssertEqual(SharedStamp(text: "Пс 23:1 ", translationId: ogienko), take("Пс 23:1 Переклад Огієнка"))
    }

    func testLeavesTextThatNamesNothingUntouched() {
        let verse = "Бо так полюбив Бог світ"
        XCTAssertEqual(SharedStamp(text: verse, translationId: nil), take(verse))
    }
}
