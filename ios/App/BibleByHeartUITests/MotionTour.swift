import XCTest

/// Makes the parts that open, close and move do so, over sample use with sample messages
/// (`SEED_MESSAGES`), and saves a few screenshots of each on its way into the folder named by
/// `SHOT_DIR`: a message closed on home, another order, a search and a filter in the passage list,
/// the repeat and a new tag in the editor. It checks where everything stands at the end.
final class MotionTour: XCTestCase {
    @MainActor
    func testPartsFoldAndRowsMoveToTheirPlaces() {
        continueAfterFailure = false
        let app = XCUIApplication()
        app.launchArguments = ["-AppleLanguages", "(en)"]
        app.launch()
        let close = app.buttons.matching(identifier: "Close the message")
        let passages = app.buttons["Passages"]
        expect(passages, "home")
        // The sample messages stay only until bbh-api answers with its own.
        if close.firstMatch.waitForExistence(timeout: 2) {
            let messages = close.count
            sleep(1)
            burst("message") { close.firstMatch.tap() }
            XCTAssertEqual(messages - 1, close.count, "the closed message is gone")
        }

        passages.tap()
        let search = app.textFields["Search"]
        expect(search, "passage list")
        sleep(1)
        app.buttons["Sort"].tap()
        let newest = app.buttons["Newest"]
        expect(newest, "the choice of order")
        burst("order") { newest.tap() }

        search.tap()
        sleep(1)
        burst("search") { search.typeText("3") }
        search.typeText(XCUIKeyboardKey.delete.rawValue)
        search.typeText("\n")

        app.buttons["Filters"].tap()
        let fifth = app.descendants(matching: .any).matching(NSPredicate(format: "label ENDSWITH '5'")).firstMatch
        expect(fifth, "the levels of the filters")
        fifth.tap()
        burst("filter") { app.buttons["Back"].tap() }

        app.tables.cells.firstMatch.tap()
        let more = app.buttons["One day more"]
        expect(more, "the editor's repeat")
        sleep(1)
        shot("editor")
        burst("repeat") { more.tap() }
        let next = app.staticTexts.matching(NSPredicate(format: "label BEGINSWITH 'Next time'")).firstMatch
        XCTAssertTrue(next.exists, "the day it comes next")
        let newTag = app.buttons["+ New tag"]
        burst("tag") { newTag.tap() }
        XCTAssertFalse(newTag.exists, "the field took the chip's place")
        burst("tag-closed") { app.typeText("Hope\n") }
        XCTAssertTrue(newTag.waitForExistence(timeout: 3), "the chip is back once the tag is on")
        app.swipeUp()
        shot("editor-end")
    }

    /// Waits for `element`; when it does not come, saves the screen and fails.
    @MainActor
    private func expect(_ element: XCUIElement, _ awaited: String) {
        if element.waitForExistence(timeout: 5) { return }
        shot("failed-\(awaited)")
        XCTFail("did not come: \(awaited)")
    }

    /// Saves the screen as `act` leaves it, a few times right after another, and once at rest.
    @MainActor
    private func burst(_ name: String, _ act: () -> Void) {
        act()
        let shots = (0..<5).map { _ in XCUIScreen.main.screenshot() }
        for (i, taken) in shots.enumerated() { save(taken, "\(name)-\(i)") }
        sleep(1)
        shot("\(name)-9")
    }

    @MainActor
    private func shot(_ name: String) { save(XCUIScreen.main.screenshot(), name) }

    @MainActor
    private func save(_ taken: XCUIScreenshot, _ name: String) {
        guard let dir = ProcessInfo.processInfo.environment["SHOT_DIR"] else { return }
        try? taken.pngRepresentation.write(to: URL(fileURLWithPath: dir).appendingPathComponent("\(name).png"))
    }
}
