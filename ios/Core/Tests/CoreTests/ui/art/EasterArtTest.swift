import Core
import XCTest

final class EasterArtTest: XCTestCase {
    private let line: UInt32 = 0xFF12_3456

    /// Keeps the smallest box holding every point the paths pass through.
    private struct Bounds: PathData.Sink {
        var low: (Float, Float) = (.greatestFiniteMagnitude, .greatestFiniteMagnitude)
        var high: (Float, Float) = (-.greatestFiniteMagnitude, -.greatestFiniteMagnitude)
        mutating func moveTo(_ x: Float, _ y: Float) { add(x, y) }
        mutating func lineTo(_ x: Float, _ y: Float) { add(x, y) }
        mutating func cubicTo(_ x1: Float, _ y1: Float, _ x2: Float, _ y2: Float, _ x: Float, _ y: Float) { add(x, y) }
        mutating func close() {}
        private mutating func add(_ x: Float, _ y: Float) {
            low = (min(low.0, x), min(low.1, y))
            high = (max(high.0, x), max(high.1, y))
        }
    }

    func testEveryPathOfBothLooksIsReadAndStaysOnTheCanvas() throws {
        for trained in [true, false] {
            var box = Bounds()
            for shape in CrownOfThorns.of(trainedToday: trained, lineColor: line).shapes {
                try PathData.draw(shape.d, into: &box)
            }
            XCTAssertTrue(box.low.0 >= 0 && box.low.1 >= 0, "trained=\(trained) \(box)")
            XCTAssertTrue(box.high.0 <= CrownOfThorns.width && box.high.1 <= CrownOfThorns.height, "trained=\(trained) \(box)")
        }
    }

    func testATrainedDayIsInColorWithoutTheLineColor() {
        let shapes = CrownOfThorns.of(trainedToday: true, lineColor: line).shapes
        XCTAssertTrue(shapes.allSatisfy { $0.stroke != line && $0.fill != .solid(line) })
        XCTAssertTrue(shapes.contains { $0.fill != nil })
    }

    func testADayNotTrainedYetIsOnlyTheLineColor() {
        let shapes = CrownOfThorns.of(trainedToday: false, lineColor: line).shapes
        XCTAssertTrue(shapes.allSatisfy { $0.stroke == line || $0.fill == .solid(line) })
    }
}
