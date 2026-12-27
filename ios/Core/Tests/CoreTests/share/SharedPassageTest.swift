import Core
import XCTest

// Real share payloads, character for character: the pieces (cleaning, stamp, address) only
// compose correctly in one order, and only a whole payload proves it.
final class SharedPassageTest: XCTestCase {
    private let known = KnownTranslation.shipped

    private let ldquo = "\u{201C}"
    private let rdquo = "\u{201D}"
    private let emDash = "\u{2014}"
    private let nbsp = "\u{00A0}"

    func testTakesAYouVersionEnglishShareApart() throws {
        let shared =
            "\(ldquo)For God so loved the world, that he gave his only Son.\(rdquo)\n\nJohn 3:16 ESV\n\nhttps://www.bible.com/bible/59/JHN.3.16"
        let parsed = parseSharedPassage(shared, known)
        XCTAssertEqual("For God so loved the world, that he gave his only Son.", parsed.passageText)
        XCTAssertEqual(try addr(42, 3, 16), parsed.address)
        XCTAssertEqual(TranslationText.esv, parsed.translationId)
    }

    func testTakesAMyBibleShareApartTheColonIsTheReferencesNotTheVerses() throws {
        let shared = "Лк 2:22: \"А коли сповнились дні очищення їх за Законом Мойсеєвим.\""
        let parsed = parseSharedPassage(shared, known)
        XCTAssertEqual("А коли сповнились дні очищення їх за Законом Мойсеєвим.", parsed.passageText)
        XCTAssertEqual(try addr(41, 2, 22), parsed.address)
    }

    func testTakesTheTranslatorsNameOffAMyBibleShareAndReadsIt() {
        let parsed = parseSharedPassage("Лк 2:22: \"А коли сповнились дні очищення їх.\" (Огієнко)", known)
        XCTAssertEqual("А коли сповнились дні очищення їх.", parsed.passageText)
        XCTAssertEqual("ukr-ogi", parsed.translationId)
    }

    func testTakesALeadingCodeApartAndStillKnowsWhatItWas() {
        let parsed = parseSharedPassage("ESV [1] In the beginning, God created the heavens and the earth. Genesis 1:1", known)
        XCTAssertEqual("In the beginning, God created the heavens and the earth.", parsed.passageText)
        XCTAssertEqual(TranslationText.esv, parsed.translationId)
    }

    func testRemovesATranslationTheAppCannotFetchAndNamesNoneWhenNoLanguageGuessFits() {
        let parsed = parseSharedPassage("John 3:16 NIV\nFor God so loved the world", known)
        XCTAssertEqual("For God so loved the world", parsed.passageText)
        // Nothing named a translation, so the English reference guesses the first English one.
        XCTAssertEqual(ShippedTranslations.kjv, parsed.translationId)
    }

    func testPrefersTheNamedTranslationOverTheAddressLanguage() {
        let parsed = parseSharedPassage("Лк 2:22 \"текст\" Переклад Турконяка", known)
        XCTAssertEqual(ShippedTranslations.turkoniak, parsed.translationId)
    }

    func testKeepsAnAllCapsVerseWordOutOfTheTranslationsBusiness() {
        let parsed = parseSharedPassage("Psalms\(nbsp)23:1 \(emDash) The LORD is my shepherd", known)
        XCTAssertEqual("The LORD is my shepherd", parsed.passageText)
    }

    func testGivesNoAddressWhenTheShareCarriesNoReference() {
        let parsed = parseSharedPassage("For God so loved the world", known)
        XCTAssertNil(parsed.address)
        XCTAssertEqual("For God so loved the world", parsed.passageText)
        XCTAssertNil(parsed.translationId)
    }

    func testSurvivesAShareThatIsNothingButALink() {
        XCTAssertEqual("", parseSharedPassage("https://bible.com/x", known).passageText)
    }
}
