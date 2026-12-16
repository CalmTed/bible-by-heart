import Core
import XCTest

final class SmallIconsTest: XCTestCase {
    private let color: UInt32 = 0xFF12_3456

    private var icons: [(String, Artwork)] {
        [
            ("plus", PlusIcon.of(color)), ("minus", MinusIcon.of(color)), ("check", CheckIcon.of(color)), ("close", CloseIcon.of(color)),
            ("bug", BugIcon.of(color)),
            ("sort", SortIcon.of(color)), ("filter", FilterIcon.of(color)), ("settings", SettingsIcon.of(color)),
            ("passages", PassagesIcon.of(color)), ("stats", StatsIcon.of(color)), ("play", PlayIcon.of(color)),
            ("back", ChevronIcon.of(color, forward: false)), ("forward", ChevronIcon.of(color, forward: true)),
            ("clock", RowIcons.of(RowIcons.clock, color)), ("hourglass", RowIcons.of(RowIcons.hourglass, color)),
            ("sessions", RowIcons.of(RowIcons.sessions, color)),
            ("level", RowIcons.of(RowIcons.level, color)), ("vibration", RowIcons.of(RowIcons.vibration, color)),
            ("bars", RowIcons.of(RowIcons.bars, color)), ("book", RowIcons.of(RowIcons.book, color)),
            ("tag", RowIcons.of(RowIcons.tag, color)), ("globe", RowIcons.of(RowIcons.globe, color)),
            ("moon", RowIcons.of(RowIcons.moon, color)), ("info", RowIcons.of(RowIcons.info, color)),
            ("shield", RowIcons.of(RowIcons.shield, color)), ("doc", RowIcons.of(RowIcons.doc, color)),
            ("bell", RowIcons.of(RowIcons.bell, color)), ("textSize", RowIcons.of(RowIcons.textSize, color)),
            ("code", RowIcons.of(RowIcons.code, color)), ("download", RowIcons.of(RowIcons.download, color)),
            ("upload", RowIcons.of(RowIcons.upload, color)), ("trash", RowIcons.of(RowIcons.trash, color)),
            ("envelope", FieldIcons.envelope(color)), ("person", FieldIcons.person(color)), ("lock", FieldIcons.lock(color)),
        ]
    }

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

    func testEveryPathIsReadAndKeepsClearOfTheEdgesSoTheRoundEndsAreNotCut() throws {
        for (name, icon) in icons {
            XCTAssertEqual(24, icon.width, name)
            XCTAssertEqual(24, icon.height, name)
            for shape in icon.shapes {
                let half = shape.strokeWidth / 2
                var points = Points { x, y in
                    XCTAssertTrue(x - half >= 0 && y - half >= 0 && x + half <= 24 && y + half <= 24, "\(name) (\(x), \(y))")
                }
                try PathData.draw(shape.d, into: &points)
                XCTAssertGreaterThan(points.count, 1, name)
            }
        }
    }

    func testTheyAreDrawnOnlyInTheColorGiven() {
        for (name, icon) in icons {
            for shape in icon.shapes {
                XCTAssertEqual(color, shape.stroke, name)
                XCTAssertTrue(shape.fill == nil || shape.fill == .solid(color), name)
            }
        }
    }
}
