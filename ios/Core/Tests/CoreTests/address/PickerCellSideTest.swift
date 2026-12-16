import Core
import XCTest

final class PickerCellSideTest: XCTestCase {
    func testFewCellsStayAtTheLargestSize() {
        XCTAssertEqual(62, PickerCellSide.of(count: 21, width: 360, height: 500, maxCell: 62))
    }

    func testTheLongestChapterFitsInAPhonesRoomWithoutScrolling() {
        let side = PickerCellSide.of(count: 176, width: 360, height: 480, maxCell: 62)
        let columns = PickerCellSide.columns(width: 360, side: side)
        let rows = (176 + columns - 1) / columns
        XCTAssertLessThanOrEqual(rows * side, 480, "rows of \(side) fit")
        XCTAssertGreaterThanOrEqual(side, 30, "cells stay tappable")
    }

    func testAWideRoomTakesMoreColumnsThanATallOne() {
        let wide = PickerCellSide.of(count: 66, width: 800, height: 300, maxCell: 200)
        let tall = PickerCellSide.of(count: 66, width: 300, height: 800, maxCell: 200)
        XCTAssertEqual(wide, tall)
        XCTAssertGreaterThan(800 / wide, 300 / tall)
    }
}
