import XCTest

/// The app starts and shows its root view.
final class LaunchTest: XCTestCase {
    @MainActor
    func testTheAppOpensOnItsRootView() {
        let app = XCUIApplication()
        app.launch()
        XCTAssertTrue(app.otherElements["root"].waitForExistence(timeout: 10))
    }
}
