import Core
import XCTest

final class WelcomeOpeningTest: XCTestCase {
    func testTheWordsWaitForTheSwordToStartMoving() {
        XCTAssertGreaterThan(WelcomeOpening.wordsAfter(), Motion.introHoldMs)
    }

    func testTheButtonsComeAfterTheLastWords() {
        for words in 0...12 {
            let lastWords = WelcomeOpening.wordsAfter() + Int64(max(words - 1, 0)) * Motion.stepMs
            XCTAssertGreaterThan(WelcomeOpening.buttonsAfter(words), lastWords, "\(words) words")
        }
    }

    func testTheWholeOpeningIsUnderTwoSeconds() {
        // The welcome's title, greeting, two headings and five points.
        XCTAssertLessThan(WelcomeOpening.buttonsAfter(9) + Motion.stepMs, 2000)
    }
}
