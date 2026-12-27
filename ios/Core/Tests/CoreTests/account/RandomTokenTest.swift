import Core
import XCTest

final class RandomTokenTest: XCTestCase {
    func testBytesTurnIntoBase64UrlWithoutPadding() {
        XCTAssertEqual("", RandomToken.base64Url([]))
        XCTAssertEqual("AA", RandomToken.base64Url([0]))
        XCTAssertEqual("AAE", RandomToken.base64Url([0, 1]))
        XCTAssertEqual("AAEC", RandomToken.base64Url([0, 1, 2]))
        XCTAssertEqual("-_-__g", RandomToken.base64Url([251, 255, 191, 254]))
    }

    func testATokenIsLongEnoughAndNeverTheSameTwice() {
        let first = RandomToken.make()
        XCTAssertEqual(43, first.count)
        XCTAssertNotEqual(first, RandomToken.make())
    }
}
