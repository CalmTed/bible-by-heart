import Core
import XCTest

final class RowOrderTest: XCTestCase {
    private func leaving(_ before: String, _ now: String) -> String {
        RowOrder.leaving(before: before.map { String($0) }, now: now.map { String($0) }).joined()
    }

    func testARowThatLeftStaysBehindTheOneItStoodBehind() {
        XCTAssertEqual("abcd", leaving("abcd", "abd"))
        XCTAssertEqual("abcd", leaving("abcd", "bcd"))
        XCTAssertEqual("abcd", leaving("abcd", "abc"))
    }

    func testRowsThatLeftTogetherKeepTheirOrder() {
        XCTAssertEqual("abcd", leaving("abcd", "ad"))
        XCTAssertEqual("abcd", leaving("abcd", "d"))
        XCTAssertEqual("abc", leaving("abc", ""))
    }

    func testANewRowStandsInItsOwnPlace() {
        XCTAssertEqual("abxc", leaving("abc", "axc"))
        XCTAssertEqual("abcx", leaving("abc", "abcx"))
        XCTAssertEqual("abc", leaving("", "abc"))
    }

    func testARowThatLeftFollowsItsNeighbourToTheNeighboursNewPlace() {
        XCTAssertEqual("cab", leaving("abc", "ca"))
    }
}
