import Core
import XCTest

final class EasterArtTest: XCTestCase {
    private let line: UInt32 = 0xFF12_3456

    private let pictures: [(String, (Bool, UInt32) -> Artwork)] = [
        ("crown", { CrownOfThorns.of(trainedToday: $0, lineColor: $1) }),
        ("closed tomb", { Tomb.of(open: false, trainedToday: $0, lineColor: $1) }),
        ("open tomb", { Tomb.of(open: true, trainedToday: $0, lineColor: $1) }),
    ]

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
        for (name, of) in pictures {
            for trained in [true, false] {
                let art = of(trained, line)
                var box = Bounds()
                for shape in art.shapes { try PathData.draw(shape.d, into: &box) }
                XCTAssertTrue(box.low.0 >= 0 && box.low.1 >= 0, "\(name) trained=\(trained) \(box)")
                XCTAssertTrue(box.high.0 <= art.width && box.high.1 <= art.height, "\(name) trained=\(trained) \(box)")
            }
        }
    }

    func testATrainedDayIsInColorWithoutTheLineColor() {
        for (name, of) in pictures {
            let shapes = of(true, line).shapes
            XCTAssertTrue(shapes.allSatisfy { $0.stroke != line && $0.fill != .solid(line) }, name)
            XCTAssertTrue(shapes.contains { $0.fill != nil }, name)
        }
    }

    func testADayNotTrainedYetIsOnlyTheLineColor() {
        for (name, of) in pictures {
            XCTAssertTrue(of(false, line).shapes.allSatisfy { $0.stroke == line || $0.fill == .solid(line) }, name)
        }
    }
}
