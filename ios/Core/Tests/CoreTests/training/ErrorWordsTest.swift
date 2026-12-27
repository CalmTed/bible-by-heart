import Core
import XCTest

final class ErrorWordsTest: XCTestCase {
    private typealias F = GeneratorFixtures

    func testEachWrongWordIsCountedOverThePassagesHistoryMostOftenFirst() {
        let history = [
            F.entry("j", 1, .l30, errorCount: 2, wrongWords: [WrongWord(index: 3, given: "lovd"), WrongWord(index: 7, given: "son")]),
            F.entry("j", 2, .l30, errorCount: 2, wrongWords: [WrongWord(index: 7, given: "son"), WrongWord(index: 3, given: "loved.")]),
            F.entry("j", 3, .l30, errorCount: 1, wrongWords: [WrongWord(index: 7, given: "son")]),
            F.entry("other", 4, .l30, errorCount: 1, wrongWords: [WrongWord(index: 3, given: "lovd")]),
        ]
        XCTAssertEqual(
            [
                ErrorWord(index: 7, given: "son", times: 3), ErrorWord(index: 3, given: "lovd", times: 1),
                ErrorWord(index: 3, given: "loved.", times: 1),
            ],
            ErrorWords.of(history, "j")
        )
    }

    func testAPassageNeverWrongHasNone() {
        XCTAssertEqual([], ErrorWords.of([F.entry("j", 1, .l30)], "j"))
    }
}
