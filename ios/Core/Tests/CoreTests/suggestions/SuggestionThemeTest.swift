import Core
import XCTest

final class SuggestionThemeTest: XCTestCase {
    func testEveryTopicNameIsAStringTheAndroidAppHas() throws {
        let strings = try String(contentsOf: ShippedSuggestions.androidStrings, encoding: .utf8)
        for theme in SuggestionTheme.allCases {
            XCTAssertTrue(strings.contains("name=\"\(theme.titleKey)\""), theme.titleKey)
        }
    }
}
