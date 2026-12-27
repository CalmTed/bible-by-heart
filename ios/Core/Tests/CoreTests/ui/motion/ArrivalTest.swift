import Core
import XCTest

final class ArrivalTest: XCTestCase {
    private final class Now { var ms: Int64 = 5_000 }

    func testAViewOnTheDisplayForTheFirstTimeWaitsForNothing() {
        var arrival = Arrival { 5_000_000_000 }
        XCTAssertEqual(0, arrival.waitMs)
        arrival.arrived()
        XCTAssertEqual(0, arrival.waitMs)
    }

    func testAViewThatCameBackWaitsUntilItsScreenRests() {
        let now = Now()
        var arrival = Arrival { now.ms * 1_000_000 }
        arrival.arrived()
        now.ms += 60_000
        arrival.arrived()
        XCTAssertEqual(Motion.afterEnterMs, arrival.waitMs)
        now.ms += 100
        XCTAssertEqual(Motion.afterEnterMs - 100, arrival.waitMs)
        now.ms += Motion.afterEnterMs
        XCTAssertEqual(0, arrival.waitMs)
    }
}
