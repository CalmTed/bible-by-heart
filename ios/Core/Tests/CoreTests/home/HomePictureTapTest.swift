import Core
import XCTest

final class HomePictureTapTest: XCTestCase {
    private let lineColor: UInt32 = 0xFF3A_322A

    func testATapEndsOnTheStillPictureInEveryKindAndState() {
        for kind in HomePicture.Kind.allCases {
            for trained in [false, true] {
                XCTAssertEqual(
                    HomePicture.of(kind, trainedToday: trained, lineColor: lineColor),
                    HomePicture.tapEffect(kind, trainedToday: trained, lineColor: lineColor).base,
                    "\(kind) trained=\(trained)"
                )
            }
        }
    }
}
