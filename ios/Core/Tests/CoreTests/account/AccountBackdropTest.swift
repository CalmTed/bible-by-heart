import Core
import XCTest

final class AccountBackdropTest: XCTestCase {
    /// Counts the points a path passes through and checks each against the canvas.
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

    func testEveryPathIsReadAndStaysOnItsCanvas() throws {
        for palette in [Palette.light, Palette.dark] {
            let backdrop = AccountBackdrop.of(palette)
            XCTAssertEqual(3, backdrop.shapes.count)
            for shape in backdrop.shapes {
                var points = Points { x, y in XCTAssertTrue((0...360).contains(x) && (0...720).contains(y), "(\(x), \(y))") }
                try PathData.draw(shape.d, into: &points)
                XCTAssertGreaterThan(points.count, 1)
            }
        }
    }

    func testTheStripeIsAccentAndTheBandsAreSurfaceInEachAppearance() {
        for palette in [Palette.light, Palette.dark] {
            let shapes = AccountBackdrop.of(palette).shapes
            guard case .linear(_, _, _, _, let colors, _)? = shapes[0].fill else { return XCTFail("the stripe is not a gradient") }
            XCTAssertEqual(palette.gradientTop & 0x00FF_FFFF, colors[0] & 0x00FF_FFFF)
            XCTAssertEqual(.solid(palette.surface), shapes[1].fill)
            XCTAssertEqual(.solid(palette.surface), shapes[2].fill)
        }
    }

    func testTheBackdropHasNoStrokes() {
        XCTAssertTrue(AccountBackdrop.of(.dark).shapes.allSatisfy { $0.stroke == nil })
    }
}
