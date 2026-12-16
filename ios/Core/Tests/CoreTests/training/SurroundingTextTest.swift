import Core
import XCTest

final class SurroundingTextTest: XCTestCase {
    func testATextThatFitsShowsWhole() {
        XCTAssertEqual("For God so loved", SurroundingText.tail("For God so loved") { _ in true })
    }

    func testATextTooLongKeepsItsLastWordsLedByAnEllipsis() {
        let shown = SurroundingText.tail("For God so loved the world") { $0.count <= 14 }
        XCTAssertEqual("… loved the world", SurroundingText.tail("For God so loved the world") { $0.count <= 17 })
        XCTAssertEqual("… the world", shown)
    }

    func testTheLastWordStaysEvenWhenNothingFits() {
        XCTAssertEqual("… world", SurroundingText.tail("For God so loved the world") { _ in false })
    }
}
