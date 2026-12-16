import Core
import XCTest

final class TrainingSwipeTest: XCTestCase {
    private let width: Float = 1000

    func testADragLetGoPastHalfTheWaySettlesOnTheTestBeside() {
        XCTAssertTrue(TrainingSwipe.settlesBeside(600, velocity: 0, width: width))
        XCTAssertTrue(TrainingSwipe.settlesBeside(-600, velocity: 0, width: width))
    }

    func testADragLetGoShortOfHalfTheWaySettlesBack() {
        XCTAssertFalse(TrainingSwipe.settlesBeside(300, velocity: 0, width: width))
        XCTAssertFalse(TrainingSwipe.settlesBeside(-300, velocity: 0, width: width))
    }

    func testAFlickCarriesAShortDragToTheTestBeside() {
        XCTAssertTrue(TrainingSwipe.settlesBeside(200, velocity: 2000, width: width))
        XCTAssertTrue(TrainingSwipe.settlesBeside(-200, velocity: -2000, width: width))
    }

    func testAFlickBackTheOtherWaySettlesBack() {
        XCTAssertFalse(TrainingSwipe.settlesBeside(600, velocity: -3000, width: width))
        XCTAssertFalse(TrainingSwipe.settlesBeside(-600, velocity: 3000, width: width))
    }

    func testNothingSettlesBesideWithoutAMoveOrAWidth() {
        XCTAssertFalse(TrainingSwipe.settlesBeside(0, velocity: 5000, width: width))
        XCTAssertFalse(TrainingSwipe.settlesBeside(600, velocity: 0, width: 0))
    }
}
