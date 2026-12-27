import Core
import XCTest

final class MoveReportTest: XCTestCase {
    func testAReportHoldsTheReasonAndBothVersions() {
        XCTAssertEqual(
            "Not moved:\n\nstate version 9 is not one the old app wrote\n\nApp 0.3.19, iOS 17.5",
            MoveReport.text(
                intro: "Not moved:", reason: "state version 9 is not one the old app wrote", appVersion: "0.3.19", iosVersion: "17.5")
        )
    }
}
