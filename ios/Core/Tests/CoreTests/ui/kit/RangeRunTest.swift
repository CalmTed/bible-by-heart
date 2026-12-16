import Core
import XCTest

final class RangeRunTest: XCTestCase {
    // Five names of 60 points each.
    private func edges(_ start: Float, _ end: Float, movingStart: Bool) -> [Float] {
        let edges = RangeRun.edges(start: start, end: end, movingStart: movingStart, width: 300, count: 5)
        return [edges.left, edges.right]
    }

    private func settled(_ left: Float, _ right: Float) -> [Int] {
        let run = RangeRun.settled(left: left, right: right, width: 300, count: 5)
        return [run.from, run.to]
    }

    func testThePlateStaysInsideThePill() {
        XCTAssertEqual([0, 300], edges(-40, 360, movingStart: true))
        XCTAssertEqual([0, 300], edges(-40, 360, movingStart: false))
    }

    func testTheEndNotDraggedGivesWayToTheDraggedOneKeepingOneNameBetween() {
        XCTAssertEqual([60, 120], edges(60, 30, movingStart: false))
        XCTAssertEqual([180, 240], edges(210, 240, movingStart: true))
        XCTAssertEqual([0, 60], edges(250, 60, movingStart: true))
    }

    func testAPlateLetGoSettlesOnTheNearestWholeNames() {
        XCTAssertEqual([1, 3], settled(80, 230))
        XCTAssertEqual([0, 4], settled(20, 290))
        XCTAssertEqual([2, 2], settled(110, 170))
    }

    func testASettledRunIsNeverEmpty() {
        XCTAssertEqual([4, 4], settled(290, 300))
        XCTAssertEqual([0, 0], settled(0, 10))
    }

    func testATapFindsTheNameUnderTheFinger() {
        XCTAssertEqual(0, RangeRun.index(at: 10, width: 300, count: 5))
        XCTAssertEqual(2, RangeRun.index(at: 150, width: 300, count: 5))
        XCTAssertEqual(4, RangeRun.index(at: 300, width: 300, count: 5))
        XCTAssertEqual(0, RangeRun.index(at: -5, width: 300, count: 5))
    }

    func testANameIsLitAsFarAsThePlateCoversIt() {
        XCTAssertEqual(1, RangeRun.covered(1, left: 60, right: 180, width: 300, count: 5))
        XCTAssertEqual(0.5, RangeRun.covered(0, left: 30, right: 180, width: 300, count: 5))
        XCTAssertEqual(0, RangeRun.covered(4, left: 30, right: 180, width: 300, count: 5))
    }
}
