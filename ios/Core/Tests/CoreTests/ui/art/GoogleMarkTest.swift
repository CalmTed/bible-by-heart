import Core
import XCTest

final class GoogleMarkTest: XCTestCase {
    private struct Points: PathData.Sink {
        var count = 0
        var outside = 0
        mutating func moveTo(_ x: Float, _ y: Float) { see(x, y) }
        mutating func lineTo(_ x: Float, _ y: Float) { see(x, y) }
        mutating func cubicTo(_ x1: Float, _ y1: Float, _ x2: Float, _ y2: Float, _ x: Float, _ y: Float) { see(x, y) }
        mutating func close() {}
        private mutating func see(_ x: Float, _ y: Float) {
            count += 1
            if x < 0 || y < 0 || x > 48 || y > 48 { outside += 1 }
        }
    }

    func testTheGIsFourFilledPartsInGooglesColorsInsideItsCanvas() throws {
        let mark = GoogleMark.artwork
        XCTAssertEqual([.solid(0xFFEA_4335), .solid(0xFF42_85F4), .solid(0xFFFB_BC05), .solid(0xFF34_A853)], mark.shapes.map(\.fill))
        for shape in mark.shapes {
            var points = Points()
            try PathData.draw(shape.d, into: &points)
            XCTAssertGreaterThan(points.count, 3)
            XCTAssertEqual(0, points.outside)
        }
    }
}
