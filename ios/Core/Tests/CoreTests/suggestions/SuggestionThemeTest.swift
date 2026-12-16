import Core
import XCTest

final class SuggestionThemeTest: XCTestCase {
    func testTopicNamesAreEnglishForEnglishBooks() {
        XCTAssertEqual(.english, SuggestionTheme.nameLanguage(.english))
    }

    func testTopicNamesAreUkrainianForUkrainianBooks() {
        XCTAssertEqual(.ukrainian, SuggestionTheme.nameLanguage(.ukrainian))
    }

    func testTopicNamesAreUkrainianForRussianBooksBecauseThereIsNoRussianInterface() {
        XCTAssertEqual(.ukrainian, SuggestionTheme.nameLanguage(.russian))
    }

    func testEveryTopicNameIsAStringTheAndroidAppHas() throws {
        let strings = try String(contentsOf: ShippedSuggestions.androidStrings, encoding: .utf8)
        for theme in SuggestionTheme.allCases {
            XCTAssertTrue(strings.contains("name=\"\(theme.titleKey)\""), theme.titleKey)
        }
    }
}
