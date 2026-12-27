import Core
import XCTest

final class TrophyCupTest: XCTestCase {
    private let cup = TrophyCup.of(Palette.light.trophy)

    /// Checks every point a path passes through against `inside`.
    private struct Points: PathData.Sink {
        var count = 0
        let inside: (Float, Float) -> Void
        mutating func moveTo(_ x: Float, _ y: Float) { see(x, y) }
        mutating func lineTo(_ x: Float, _ y: Float) { see(x, y) }
        mutating func cubicTo(_ x1: Float, _ y1: Float, _ x2: Float, _ y2: Float, _ x: Float, _ y: Float) { see(x, y) }
        mutating func close() {}
        private mutating func see(_ x: Float, _ y: Float) {
            count += 1
            inside(x, y)
        }
    }

    func testEveryPathIsReadAndStaysOnTheCanvas() throws {
        for shape in cup.shapes {
            var points = Points { x, y in
                XCTAssertTrue((0...TrophyCup.size).contains(x) && (0...TrophyCup.size).contains(y), "\(x),\(y)")
            }
            try PathData.draw(shape.d, into: &points)
            XCTAssertGreaterThan(points.count, 0)
        }
    }

    func testTheCupIsOneFlatColorWithNoGradient() {
        var colors = Set<UInt32>()
        for shape in cup.shapes {
            if let stroke = shape.stroke { colors.insert(stroke) }
            switch shape.fill {
            case .solid(let color): colors.insert(color)
            case .linear: XCTFail("gradient fill")
            case nil: break
            }
        }
        XCTAssertEqual([Palette.light.trophy], colors)
        XCTAssertTrue(cup.shapes.contains { $0.fill != nil }, "the body is filled")
    }
}
