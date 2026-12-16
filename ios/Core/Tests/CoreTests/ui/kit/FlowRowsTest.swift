import Core
import XCTest

final class FlowRowsTest: XCTestCase {
    private func size(_ width: Float, _ height: Float = 40) -> FlowRows.Size { FlowRows.Size(width: width, height: height) }

    private func place(_ x: Float, _ y: Float) -> FlowRows.Place { FlowRows.Place(x: x, y: y) }

    func testItemsGoSideBySideWithTheGapBetweenThem() {
        let laid = FlowRows.place([size(50), size(70)], width: 200, gap: 8)

        XCTAssertEqual([place(0, 0), place(58, 0)], laid.places)
        XCTAssertEqual(40, laid.height)
    }

    func testAnItemThatDoesNotFitStartsANewRowBelowTheTallestOfTheRow() {
        let laid = FlowRows.place([size(90, 40), size(90, 50), size(30)], width: 200, gap: 8)

        XCTAssertEqual([place(0, 0), place(98, 0), place(0, 58)], laid.places)
        XCTAssertEqual(98, laid.height)
    }

    func testAnItemWiderThanARowHasARowOfItsOwn() {
        let laid = FlowRows.place([size(30), size(260), size(30)], width: 200, gap: 8)

        XCTAssertEqual([place(0, 0), place(0, 48), place(0, 96)], laid.places)
        XCTAssertEqual(136, laid.height)
    }

    func testNoItemsTakeNoRoom() {
        let laid = FlowRows.place([], width: 200, gap: 8)

        XCTAssertEqual([], laid.places)
        XCTAssertEqual(0, laid.height)
    }
}
