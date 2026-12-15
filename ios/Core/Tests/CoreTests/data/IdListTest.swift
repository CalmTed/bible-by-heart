import Core
import XCTest

final class IdListTest: XCTestCase {
    func testIdsJoinWithCommasAndAnIdHoldingOneIsRefused() throws {
        XCTAssertEqual("", try IdList.join([]))
        XCTAssertEqual([], IdList.split(""))
        XCTAssertEqual("t1,t2", try IdList.join(["t1", "t2"]))
        XCTAssertEqual(["t1", "t2"], IdList.split("t1,t2"))
        XCTAssertThrowsError(try IdList.join(["a,b"]))
        XCTAssertThrowsError(try IdList.join([""]))
    }
}
