import XCTest

/// Opens the report form from home (the app must have passages: `scripts/mac.ps1 seed <months>`
/// first) and saves a screenshot of it into the folder named by `SHOT_DIR`. It checks that the
/// form's intro names the iPhone's system, never Android. Nothing is sent.
final class ReportTour: XCTestCase {
    @MainActor
    func testTheReportFormNamesTheIPhonesSystem() {
        continueAfterFailure = false
        let app = XCUIApplication()
        app.launchArguments = ["-AppleLanguages", "(en)"]
        app.launch()
        let open = app.buttons["Report a problem or a wish"]
        expect(open, "home's report button")
        open.tap()
        let intro = app.staticTexts.matching(NSPredicate(format: "label BEGINSWITH %@", "Something went wrong")).firstMatch
        expect(intro, "the report form")
        shot("report")
        XCTAssertTrue(intro.label.contains("iOS versions"), intro.label)
        XCTAssertFalse(intro.label.contains("Android"), intro.label)
    }

    /// Waits for `element`; when it does not come, saves the screen and fails.
    @MainActor
    private func expect(_ element: XCUIElement, _ awaited: String) {
        if element.waitForExistence(timeout: 8) { return }
        shot("failed-\(awaited)")
        XCTFail("did not come: \(awaited)")
    }

    @MainActor
    private func shot(_ name: String) {
        // Lets a screen's entrance settle first.
        sleep(1)
        guard let dir = ProcessInfo.processInfo.environment["SHOT_DIR"] else { return }
        let png = XCUIScreen.main.screenshot().pngRepresentation
        try? png.write(to: URL(fileURLWithPath: dir).appendingPathComponent("\(name).png"))
    }
}
