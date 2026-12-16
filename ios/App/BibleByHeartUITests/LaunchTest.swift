import XCTest

/// The app starts and shows its root view.
final class LaunchTest: XCTestCase {
    @MainActor
    func testTheAppOpensOnItsRootView() {
        let app = XCUIApplication()
        app.launch()
        XCTAssertTrue(app.otherElements["root"].waitForExistence(timeout: 10))
    }

    /// The simulator's language is English.
    @MainActor
    func testANewInstallOpensOnTheWelcomeWithItsWaysOnAfterTheOpening() {
        let app = XCUIApplication()
        app.launch()
        XCTAssertTrue(app.staticTexts["HELLO"].waitForExistence(timeout: 10))
        XCTAssertTrue(app.buttons["Choose passages"].waitForExistence(timeout: 5))
        XCTAssertTrue(app.buttons["Go to home"].exists)
    }

    @MainActor
    func testGoToHomeShowsHomeWithItsToolbar() {
        let app = XCUIApplication()
        app.launch()
        let goHome = app.buttons["Go to home"]
        XCTAssertTrue(goHome.waitForExistence(timeout: 10))
        goHome.tap()
        XCTAssertTrue(app.buttons["Passages"].waitForExistence(timeout: 5))
        XCTAssertTrue(app.buttons["Stats"].exists)
        XCTAssertTrue(app.buttons["Settings"].exists)
    }
}
