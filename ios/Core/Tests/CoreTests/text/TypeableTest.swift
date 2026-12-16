import Core
import XCTest

final class TypeableTest: XCTestCase {
    private let ukrainianAlphabet = "АБВГҐДЕЄЖЗИІЇЙКЛМНОПРСТУФХЦЧШЩЬЮЯ"
    private let russianAlphabet = "АБВГДЕЁЖЗИЙКЛМНОПРСТУФХЦЧШЩЪЫЬЭЮЯ"

    func testEveryUkrainianLetterInBothCasesIsTypeableInUkrainian() {
        XCTAssertEqual(33, ukrainianAlphabet.unicodeScalars.count)
        let text = ukrainianAlphabet + ukrainianAlphabet.lowercased()

        XCTAssertEqual([], Typeable.untypeable(text, .ukrainian))
    }

    func testEveryRussianLetterInBothCasesIsTypeableInRussian() {
        XCTAssertEqual(33, russianAlphabet.unicodeScalars.count)
        let text = russianAlphabet + russianAlphabet.lowercased()

        XCTAssertEqual([], Typeable.untypeable(text, .russian))
    }

    func testRussianOnlyLettersAreNotTypeableInUkrainian() {
        XCTAssertEqual(["ъ", "ы", "э", "ё", "Ы"], Typeable.untypeable("ъыэёЫ", .ukrainian))
    }

    func testUkrainianOnlyLettersAreNotTypeableInRussian() {
        XCTAssertEqual(["є", "і", "ї", "ґ"], Typeable.untypeable("єіїґ", .russian))
    }

    func testALatinLetterInCyrillicTextIsNotTypeable() {
        // a Latin c among Cyrillic letters, as a scanned text carries it
        XCTAssertEqual(["c"], Typeable.untypeable("Бог cвіт", .ukrainian))
    }

    func testCyrillicIsNotTypeableInEnglish() {
        XCTAssertEqual(["\u{043E}"], Typeable.untypeable("God s\u{043E} loved", .english))
    }

    func testDigitsSpaceAndTheBasicPunctuationAreTypeableInEveryLanguage() {
        let shared = "0123456789 .,:;!?'\"-"

        for language in BookNameLanguage.allCases {
            XCTAssertEqual([], Typeable.untypeable(shared, language))
        }
    }

    func testTypographyIsNotTypeableAndEachCharacterIsListedOnce() {
        let text = "Light\u{2014}life\u{2026} \u{201C}Yes\u{201D} \u{2014} \u{2018}no\u{2019}\u{00A0}end"

        XCTAssertEqual(
            ["\u{2014}", "\u{2026}", "\u{201C}", "\u{201D}", "\u{2018}", "\u{2019}", "\u{00A0}"],
            Typeable.untypeable(text, .english)
        )
    }

    func testEditorialMarksAndOtherAsciiAreNotTypeable() {
        XCTAssertEqual(["[", "]", "(", "*", "_"], Typeable.untypeable("[and] (he* _", .english))
    }

    func testACharacterOutsideTheBasicPlaneIsOneCharacter() {
        XCTAssertEqual(["🙏"], Typeable.untypeable("Amen 🙏", .english))
    }

    func testTypographyFoldsIntoItsTypeableTwins() {
        XCTAssertEqual(
            "Light-life... \"Yes\" - 'no' end",
            Typeable.fold("Light\u{2014}life\u{2026} \u{201C}Yes\u{201D} \u{2014} \u{2018}no\u{2019} end")
        )
    }

    func testTheUkrainianApostropheAndGuillemetsFoldIntoTypeableOnes() {
        let folded = Typeable.fold("\u{00AB}Об\u{02BC}єднані\u{00BB} сім\u{2019}ї й сім`ї")

        XCTAssertEqual("\"Об'єднані\" сім'ї й сім'ї", folded)
    }

    func testInvisibleSpacesAndLineBreaksFoldIntoTheSpace() {
        XCTAssertEqual("God so  loved the world", Typeable.fold("God\u{00A0}so\n\tloved\u{202F}the\u{2009}world"))
    }

    func testFoldedTypographyIsTypeableInEveryLanguage() {
        let typography =
            "\u{2014}\u{2013}\u{2011}\u{2212}\u{2015}\u{201C}\u{201D}\u{201E}\u{00AB}\u{00BB}\u{2018}\u{2019}\u{201A}`\u{00B4}\u{2032}\u{2033}\u{2026} \u{00A0}\u{202F}\u{2009}\u{2007}\t\n\r"

        for language in BookNameLanguage.allCases {
            XCTAssertEqual([], Typeable.untypeable(Typeable.fold(typography), language))
        }
    }

    func testFoldLeavesTypeableTextAndOtherCharactersAlone() {
        let text = "Бог любить світ. [and] ★ 🙏 c"

        XCTAssertEqual(text, Typeable.fold(text))
        XCTAssertNil(Typeable.twin("["))
        XCTAssertEqual("-", Typeable.twin("\u{2014}"))
    }

    func testTextOfUnknownLanguageIsCheckedInTheLanguageThatTypesMostOfIt() {
        let all = [BookNameLanguage.ukrainian] + BookNameLanguage.allCases

        XCTAssertEqual(["★"], Typeable.untypeableInAny("For God so loved ★", all))
        XCTAssertEqual(["ы"], Typeable.untypeableInAny("Бог любить світ ы", all))
        // a tie keeps the first language
        XCTAssertEqual(["★"], Typeable.untypeableInAny("★", all))
        XCTAssertEqual(["ы", "э"], Typeable.untypeableInAny("ыэ і", [.ukrainian, .english]))
    }

    func testACharacterIsShownItselfUnlessItDrawsNothing() {
        XCTAssertEqual("★", Typeable.shown("★"))
        XCTAssertEqual("🙏", Typeable.shown("🙏"))
        XCTAssertEqual("U+200B", Typeable.shown("\u{200B}"))
        XCTAssertEqual("U+0009", Typeable.shown("\t"))
        XCTAssertEqual("U+2003", Typeable.shown("\u{2003}"))
    }

    func testACharacterIsDescribedWithItsCodePoint() {
        XCTAssertEqual("\"\u{2014}\" (U+2014)", Typeable.describe("\u{2014}"))
        XCTAssertEqual("\"\u{00A0}\" (U+00A0)", Typeable.describe("\u{00A0}"))
        XCTAssertEqual("\"🙏\" (U+1F64F)", Typeable.describe("🙏"))
    }
}
