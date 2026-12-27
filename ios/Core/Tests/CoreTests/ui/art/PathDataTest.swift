import Core
import XCTest

final class PathDataTest: XCTestCase {
    /// Writes every command down, so a path reads back as text.
    private struct Recorder: PathData.Sink {
        var calls: [String] = []
        mutating func moveTo(_ x: Float, _ y: Float) { calls.append("M \(x) \(y)") }
        mutating func lineTo(_ x: Float, _ y: Float) { calls.append("L \(x) \(y)") }
        mutating func cubicTo(_ x1: Float, _ y1: Float, _ x2: Float, _ y2: Float, _ x: Float, _ y: Float) {
            calls.append("C \(x1) \(y1) \(x2) \(y2) \(x) \(y)")
        }
        mutating func close() { calls.append("Z") }
    }

    private func read(_ d: String) throws -> [String] {
        var recorder = Recorder()
        try PathData.draw(d, into: &recorder)
        return recorder.calls
    }

    func testEveryCommandIsDrawnAtItsAbsolutePosition() throws {
        XCTAssertEqual(
            ["M 1.0 2.0", "L 3.5 4.0", "L 10.0 4.0", "L 10.0 -2.0", "C 1.0 2.0 3.0 4.0 5.0 6.0", "Z"],
            try read("M1 2L3.5 4H10V-2C1 2 3 4 5 6Z")
        )
    }

    func testNumbersRepeatTheirCommandAndPairsAfterAMoveAreLines() throws {
        XCTAssertEqual(["M 0.0 0.0", "L 1.0 1.0", "L 2.0 0.0", "L 3.0 3.0", "L 4.0 4.0"], try read("M0 0 1 1 2 0L3 3 4 4"))
    }

    func testASignStartsTheNextNumber() throws {
        XCTAssertEqual(["M 1.5 -2.0", "L -3.0 -0.5"], try read("M1.5-2L-3-.5"))
    }

    func testAnUnsupportedCommandIsRefused() {
        XCTAssertThrowsError(try read("M0 0A1 1 0 0 1 2 2"))
        XCTAssertThrowsError(try read("M0 0l1 1"))
    }

    func testACommandMissingNumbersIsRefused() {
        XCTAssertThrowsError(try read("M0 0C1 1 2 2"))
        XCTAssertThrowsError(try read("1 2"))
    }
}
