import Core
import XCTest

final class SuggestionThemeTest: XCTestCase {
    func testTheTopicsOfAServedListAreThoseAndroidShowsOrTheListIsRefusedOnBoth() throws {
        let kjv = try XCTUnwrap(ShippedTranslations.all.first { $0.id == ShippedTranslations.kjv })
        for testCase in try Fixtures.cases("suggestion-topics") {
            let text = try testCase.string("list")
            guard try testCase.bool("accepted") else {
                XCTAssertThrowsError(try Suggestions.read(text), text)
                continue
            }
            let topics = PassagePicker(try Suggestions.read(text), kjv).topics
            let expected = try testCase.array("topics")
            XCTAssertEqual(try expected.map { try $0.string("code") }, topics.map(\.theme.code), text)
            XCTAssertEqual(
                try expected.map { try $0.strings("names") },
                topics.map { topic in BookNameLanguage.allCases.map { topic.theme.name($0) } }, text)
            XCTAssertEqual(try expected.map { try $0.strings("ids") }, topics.map { $0.passages.map(\.id) }, text)
        }
    }
}
