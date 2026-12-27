import Foundation
import XCTest

@testable import Core

final class LogTextTest: XCTestCase {
    private let utc = TimeZone(identifier: "UTC") ?? .current
    /// 2026-12-08T06:48:12Z.
    private let morning: Int64 = 1_796_712_492_000

    private func entry(_ kind: LogKind, _ message: String) -> LogEntry {
        LogEntry(id: "id-\(message)", createdAt: morning, kind: kind, tag: "training", message: message)
    }

    func testALineHasItsTimeInTheZoneItIsWrittenIn() {
        XCTAssertEqual("2026-12-08 06:48:12 EVENT training: session ended", LogText.line(entry(.event, "session ended"), zone: utc))
        let plusTwo = TimeZone(secondsFromGMT: 2 * 3600) ?? .current
        XCTAssertEqual("2026-12-08 08:48:12 EVENT training: session ended", LogText.line(entry(.event, "session ended"), zone: plusTwo))
    }

    func testAnErrorLineSaysErrorAndAnEventLineSaysEvent() {
        XCTAssertEqual("2026-12-08 06:48:12 ERROR training: SQLiteException", LogText.line(entry(.error, "SQLiteException"), zone: utc))
    }

    func testTheExportStartsWithTheVersionAndKeepsTheOrderGiven() {
        let newer = entry(.error, "IOException")
        let older = entry(.event, "test kept")
        XCTAssertEqual(
            [
                "Bible by Heart 0.3.30",
                "2026-12-08 06:48:12 ERROR training: IOException",
                "2026-12-08 06:48:12 EVENT training: test kept",
            ].joined(separator: "\n"),
            LogText.export("0.3.30", [newer, older], zone: utc)
        )
    }

    func testAnEmptyLogExportsOnlyTheVersionLine() {
        XCTAssertEqual("Bible by Heart 0.3.30", LogText.export("0.3.30", [], zone: utc))
    }
}
