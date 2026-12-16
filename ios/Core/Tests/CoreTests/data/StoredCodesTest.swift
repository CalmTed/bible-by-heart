import Core
import XCTest

/// The codes enums are stored by. A stored code must keep reading back as the same value, and
/// two values must never share one.
final class StoredCodesTest: XCTestCase {
    private func assertRoundTrip<E: Equatable, C: Hashable>(_ entries: [E], _ code: (E) -> C, _ of: (C) -> E?, line: UInt = #line) {
        XCTAssertEqual(entries.count, Set(entries.map(code)).count, "codes are unique", line: line)
        for entry in entries { XCTAssertEqual(entry, of(code(entry)), line: line) }
    }

    func testEveryCodeReadsBackAsItsValue() {
        assertRoundTrip(PassageLevel.allCases, \.number, PassageLevel.of)
        assertRoundTrip(TestLevel.allCases, \.code, TestLevel.of)
        assertRoundTrip(PassageOrder.allCases, \.code, PassageOrder.of)
        assertRoundTrip(TestErrorKind.allCases, \.code, TestErrorKind.of)
        assertRoundTrip(WeeklyMetric.allCases, \.code, WeeklyMetric.of)
        assertRoundTrip(ScriptureSize.allCases, \.code, ScriptureSize.of)
        assertRoundTrip(Settings.Key.allCases, \.code, Settings.Key.of)
        assertRoundTrip(Appearance.allCases, \.code, Appearance.of)
        assertRoundTrip(AppLanguage.allCases, \.code, AppLanguage.of)
    }

    func testUnknownCodesReadAsNothing() {
        XCTAssertNil(PassageLevel.of(0))
        XCTAssertNil(TestLevel.of(12))
        XCTAssertNil(PassageOrder.of("errors"))
        XCTAssertNil(ScriptureSize.of("huge"))
        XCTAssertNil(Settings.Key.of("theme"))
        XCTAssertNil(Appearance.of("SYSTEM"))
        XCTAssertNil(AppLanguage.of("ru"))
    }

    func testStoredCodesStayAsTheOldAppWroteThem() {
        XCTAssertEqual([1, 2, 3, 4, 5], PassageLevel.allCases.map(\.number))
        XCTAssertEqual([10, 11, 20, 21, 30, 32, 40, 50], TestLevel.allCases.map(\.code))
    }

    func testEachTestLevelBelongsToThePassageLevelOfItsTens() {
        for level in TestLevel.allCases { XCTAssertEqual(level.code / 10, level.passageLevel.number) }
    }
}
