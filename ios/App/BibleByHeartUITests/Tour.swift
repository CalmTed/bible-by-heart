import XCTest

/// Walks through the app's screens and saves a screenshot of each into the folder named by
/// `SHOT_DIR` (`scripts/mac.ps1 tour`), to be looked at. It checks only that each screen opens
/// and that the back arrow and the left-edge swipe lead back. A screen that does not come leaves
/// a screenshot named `failed-` and what was awaited.
final class Tour: XCTestCase {
    @MainActor
    func testEveryScreenOpensAndLeadsBack() {
        continueAfterFailure = false
        let app = XCUIApplication()
        app.launch()
        let goHome = app.buttons["Go to home"]
        if goHome.waitForExistence(timeout: 5) {
            shot("welcome")
            goHome.tap()
        }
        let passages = app.buttons["Passages"]
        expect(passages, "home")
        XCTAssertFalse(app.buttons["Back"].exists, "home is the root: nothing to go back to")
        shot("home")

        passages.tap()
        let search = app.textFields["Search"]
        expect(search, "passage list")
        shot("list")

        app.buttons["Filters"].tap()
        expect(title(app, "Filters"), "filters")
        shot("filters")
        back(app)
        expect(search, "passage list after the filters' back arrow")

        app.buttons["Add a passage"].tap()
        app.buttons["Recommended"].firstMatch.tap()
        expect(title(app, "Choose passages"), "suggested passages")
        sleep(2)
        shot("suggested")
        // Topics are named in the interface's language, whatever the translation.
        app.buttons["Topics"].tap()
        app.buttons["Турконяк"].tap()
        expect(title(app, "Foundations of faith"), "topic names in English over a Ukrainian translation")
        sleep(2)
        shot("topics")
        swipeBack(app)
        expect(search, "passage list after the edge swipe")

        app.buttons["Add a passage"].tap()
        app.buttons["By hand"].tap()
        expect(title(app, "Book"), "address picker")
        shot("address-picker")
        back(app)
        expect(search, "passage list after the picker's back arrow")

        back(app)
        expect(passages, "home after the list's back arrow")

        app.buttons["Stats"].tap()
        let stats = title(app, "Stats")
        expect(stats, "stats")
        shot("stats")
        app.buttons["Calendar"].tap()
        expect(title(app, "Calendar"), "calendar")
        shot("calendar")
        back(app)
        expect(stats, "stats after the calendar's back arrow")
        swipeBack(app)
        expect(passages, "home after the stats' edge swipe")
        app.buttons["Train"].tap()
        sleep(2)
        shot("training")
    }

    /// A screen's title, shown in capitals.
    @MainActor
    private func title(_ app: XCUIApplication, _ text: String) -> XCUIElement {
        app.staticTexts.matching(NSPredicate(format: "label ==[c] %@", text)).firstMatch
    }

    /// Waits for `element`; when it does not come, saves the screen and fails.
    @MainActor
    private func expect(_ element: XCUIElement, _ awaited: String) {
        if element.waitForExistence(timeout: 5) { return }
        shot("failed-\(awaited)")
        XCTFail("did not come: \(awaited)")
    }

    /// Taps the back arrow at the top left.
    @MainActor
    private func back(_ app: XCUIApplication) {
        let arrow = app.buttons["Back"]
        expect(arrow, "the back arrow")
        arrow.tap()
    }

    /// Drags from the display's left edge to the right, as a thumb swipes back.
    @MainActor
    private func swipeBack(_ app: XCUIApplication) {
        let edge = app.coordinate(withNormalizedOffset: CGVector(dx: 0, dy: 0.5))
        edge.press(forDuration: 0.05, thenDragTo: app.coordinate(withNormalizedOffset: CGVector(dx: 0.8, dy: 0.5)))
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
