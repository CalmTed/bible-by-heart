import Core
import XCTest

final class BuildTimeTest: XCTestCase {
    func testTheBuildNumberSaysWhenItWasBuilt() {
        XCTAssertEqual(1_797_856_200_000, BuildTime.of("261221123"))
        XCTAssertEqual(1_798_761_600_000, BuildTime.of("270101000"))
    }

    func testANumberThatIsNoTimeSaysNothing() {
        XCTAssertNil(BuildTime.of("1"))
        XCTAssertNil(BuildTime.of("261321123"))
        XCTAssertNil(BuildTime.of("261221126"))
        XCTAssertNil(BuildTime.of("2612211230"))
        XCTAssertNil(BuildTime.of("26122112x"))
    }
}
