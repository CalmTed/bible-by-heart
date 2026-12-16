import Core
import XCTest

final class FirstWordsTest: XCTestCase {
    private let words = FirstWords([
        FirstWords.Found(passageId: "fear", text: "For God hath not given us the spirit of fear."),
        FirstWords.Found(passageId: "john", text: "For God so loved the world."),
        FirstWords.Found(passageId: "romans", text: "But God commendeth his love toward us."),
        FirstWords.Found(passageId: "isaiah", text: "For unto us a child is born."),
        FirstWords.Found(passageId: "jeremiah", text: "For I know the thoughts that I think toward you."),
    ])

    func testNothingRisesBeforeTwoLetters() {
        XCTAssertTrue(words.found("").isEmpty)
        XCTAssertTrue(words.found("F").isEmpty)
    }

    func testFindsThePassagesThatStartWithWhatIsTypedIgnoringCase() {
        XCTAssertEqual(["fear", "john"], words.found("for god").map(\.passageId))
        XCTAssertEqual(["romans"], words.found("BUT").map(\.passageId))
        XCTAssertTrue(words.found("God").isEmpty)
    }

    func testAtMostThreeRiseInTheirOrder() {
        XCTAssertEqual(["fear", "john", "isaiah"], words.found("Fo").map(\.passageId))
    }

    func testKnowsTheTextOfItsPassagesOnly() {
        XCTAssertEqual("For God so loved the world.", words.textOf("john"))
        XCTAssertNil(words.textOf("nowhere"))
    }

    func testShowsAShortTextWholeAndCutsALongOne() {
        XCTAssertEqual("For God so loved the world.", FirstWords.shown("For God so loved the world."))
        XCTAssertEqual("For God so loved the world, that he gave his onl...", FirstWords.shown(GeneratorFixtures.longText))
    }

    func testNeverCutsInsideWhatIsTyped() {
        let typed = String(GeneratorFixtures.longText.prefix(60))
        let shown = FirstWords.shown(GeneratorFixtures.longText, typed: typed)
        XCTAssertTrue(shown.hasPrefix(typed))
        XCTAssertTrue(shown.hasSuffix("..."))
    }
}
