import Core
import XCTest

final class AppearanceTest: XCTestCase {
    func testSystemFollowsThePhone() {
        XCTAssertTrue(Appearance.system.isDark(systemIsDark: true))
        XCTAssertFalse(Appearance.system.isDark(systemIsDark: false))
    }

    func testAChosenAppearanceIgnoresThePhone() {
        for systemIsDark in [true, false] {
            XCTAssertFalse(Appearance.light.isDark(systemIsDark: systemIsDark))
            XCTAssertTrue(Appearance.dark.isDark(systemIsDark: systemIsDark))
        }
    }

    func testTheStoredCodesAreAndroids() {
        XCTAssertEqual(["system", "light", "dark"], Appearance.allCases.map(\.rawValue))
        XCTAssertEqual(["small", "medium", "large"], ScriptureSize.allCases.map(\.rawValue))
    }
}
