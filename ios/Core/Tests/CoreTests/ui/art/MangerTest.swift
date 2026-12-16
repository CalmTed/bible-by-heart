import Core
import XCTest

final class MangerTest: XCTestCase {
    private let line: UInt32 = 0xFF12_3456

    /// Keeps the smallest box holding every point the paths pass through.
    private struct Bounds: PathData.Sink {
        var box: (Float, Float, Float, Float) = (
            .greatestFiniteMagnitude, .greatestFiniteMagnitude, -.greatestFiniteMagnitude, -.greatestFiniteMagnitude
        )
        mutating func moveTo(_ x: Float, _ y: Float) { add(x, y) }
        mutating func lineTo(_ x: Float, _ y: Float) { add(x, y) }
        mutating func cubicTo(_ x1: Float, _ y1: Float, _ x2: Float, _ y2: Float, _ x: Float, _ y: Float) { add(x, y) }
        mutating func close() {}
        private mutating func add(_ x: Float, _ y: Float) {
            box = (min(box.0, x), min(box.1, y), max(box.2, x), max(box.3, y))
        }
    }

    func testEveryPathOfBothLooksIsReadAndStaysOnTheCanvas() throws {
        for trained in [true, false] {
            var bounds = Bounds()
            for shape in Manger.of(trainedToday: trained, lineColor: line).shapes {
                try PathData.draw(shape.d, into: &bounds)
            }
            let box = bounds.box
            XCTAssertTrue(box.0 >= 0 && box.1 >= 0, "trained=\(trained) \(box)")
            XCTAssertTrue(box.2 <= Manger.width && box.3 <= Manger.height, "trained=\(trained) \(box)")
        }
    }

    func testATrainedDayIsColoredWithItsShadowUnderEverything() throws {
        let shapes = Manger.of(trainedToday: true, lineColor: line).shapes
        XCTAssertEqual(10, shapes.count)
        guard case .solid(let shadow)? = shapes.first?.fill else { return XCTFail("the shadow is not a solid fill") }
        XCTAssertEqual(0x1A, shadow >> 24)
        XCTAssertTrue(shapes.allSatisfy { $0.stroke != line })
        XCTAssertTrue(shapes.dropFirst().contains { if case .solid? = $0.fill { true } else { false } })
    }

    func testADayNotTrainedYetIsOnlyAnOutlineInTheLineColor() {
        let shapes = Manger.of(trainedToday: false, lineColor: line).shapes
        XCTAssertEqual(4, shapes.count)
        XCTAssertTrue(shapes.allSatisfy { $0.fill == nil && $0.stroke == line && $0.strokeWidth == 2 })
    }
}
