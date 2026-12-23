import Core
import XCTest

final class RowPlacesTest: XCTestCase {
    /// Five rows of 100 points in a list 300 high, scrolled so b, c and d are in sight.
    private let places = RowPlaces(ids: ["a", "b", "c", "d", "e"], tops: ["b": 0, "c": 100, "d": 200], height: 300)

    func testARowInSightStartsWhereItStood() {
        XCTAssertEqual(200, places.offset("d", top: 0, rowHeight: 100))
        XCTAssertEqual(-100, places.offset("b", top: 100, rowHeight: 100))
        XCTAssertEqual(0, places.offset("c", top: 100, rowHeight: 100))
    }

    func testARowFromOutOfSightStartsJustBehindTheEdgeItWasBehind() {
        XCTAssertEqual(-200, places.offset("a", top: 100, rowHeight: 100))
        XCTAssertEqual(200, places.offset("e", top: 100, rowHeight: 100))
    }

    func testARowThatWasNotThereHasNoPlaceToComeFrom() {
        XCTAssertNil(places.offset("f", top: 0, rowHeight: 100))
    }

    func testWithNoRowInSightEveryRowComesFromBelow() {
        XCTAssertEqual(300, RowPlaces(ids: ["a"], tops: [:], height: 300).offset("a", top: 0, rowHeight: 100))
    }
}
