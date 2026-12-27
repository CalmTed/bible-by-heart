import Core
import XCTest

final class TrainingProgressTest: XCTestCase {
    func testTheBarIsEmptyAtTheStartAndFullAtTheEnd() {
        XCTAssertEqual(0, TrainingProgress.barFill(0, 20))
        XCTAssertEqual(1, TrainingProgress.barFill(20, 20))
        XCTAssertEqual(0, TrainingProgress.barFill(0, 0))
    }

    func testTheBarFillsFasterAtTheStartThanLater() {
        let total = 20
        let fills = (0...total).map { TrainingProgress.barFill($0, total) }
        let steps = zip(fills, fills.dropFirst()).map { $1 - $0 }
        XCTAssertTrue(steps.allSatisfy { $0 > 0 })
        XCTAssertTrue(zip(steps, steps.dropFirst()).allSatisfy { $1 < $0 })
        XCTAssertGreaterThan(TrainingProgress.barFill(10, total), 0.5)
    }

    func testATapLandsOnTheNearestDotWithinReach() {
        let lefts: [Double] = [0, 20, 40]
        let widths: [Double] = [10, 30, 10]
        XCTAssertEqual(0, TrainingProgress.dotAt(3, lefts, widths, reach: 12))
        XCTAssertEqual(1, TrainingProgress.dotAt(30, lefts, widths, reach: 12))
        XCTAssertEqual(2, TrainingProgress.dotAt(52, lefts, widths, reach: 12))
        XCTAssertNil(TrainingProgress.dotAt(70, lefts, widths, reach: 12))
        XCTAssertNil(TrainingProgress.dotAt(5, [], [], reach: 12))
    }

    func testOnlyTheTestLookedBackAtIsWideWhileLookingBack() {
        XCTAssertEqual(3, TrainingProgress.wideDot(done: 3, looking: nil))
        XCTAssertEqual(1, TrainingProgress.wideDot(done: 3, looking: 1))
    }

    func testADotEasesBetweenItsSizesInWholePoints() {
        XCTAssertEqual(8, TrainingProgress.between(8, 22, 0))
        XCTAssertEqual(15, TrainingProgress.between(8, 22, 0.5))
        XCTAssertEqual(22, TrainingProgress.between(8, 22, 1))
        XCTAssertEqual(22, TrainingProgress.between(22, 8, 0))
    }
}
