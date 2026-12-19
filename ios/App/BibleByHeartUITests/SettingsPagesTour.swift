import XCTest

/// Opens each page of the settings and saves a screenshot of each into the folder named by
/// `SHOT_DIR`: the train modes, a mode added, renamed in its editor and deleted again, the tags
/// and a tag's own screen when there is one, the translation for new passages, chosen and put
/// back, and the developer's log behind the number puzzle. It checks that each change shows on
/// the page it returns to, and leaves the settings as they were.
final class SettingsPagesTour: XCTestCase {
    @MainActor
    func testEachSettingsPageOpensAndItsChangesShow() {
        continueAfterFailure = false
        let app = XCUIApplication()
        app.launchArguments = ["-AppleLanguages", "(en)"]
        app.launch()
        let open = app.buttons["Settings"]
        expect(open, "home's settings button")
        open.tap()
        expect(title(app, "Settings"), "settings")

        // Train modes: a mode added shows, its editor renames it, and a deleted one is gone.
        tapRow(app, "Train modes")
        expect(title(app, "Train modes"), "the train modes")
        shot("pages-train-modes")
        tapRow(app, "Add a mode")
        let added = row(app, "New mode")
        expect(added, "the mode added")
        // The mode added is the last one listed.
        let edits = app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@", "Edit: New mode"))
        edits.element(boundBy: edits.count - 1).tap()
        expect(title(app, "Train mode"), "the train mode's editor")
        let name = app.textFields.firstMatch
        expect(name, "the name field")
        name.tap()
        name.typeText(" two")
        shot("pages-train-mode-editor")
        // The return key closes the keyboard, which covers the delete button.
        name.typeText("\n")
        app.swipeUp()
        app.buttons["Delete mode"].firstMatch.tap()
        shot("pages-train-mode-delete")
        app.buttons.matching(NSPredicate(format: "label == %@", "Delete mode")).element(boundBy: 1).tap()
        expect(title(app, "Train modes"), "the train modes after the delete")
        XCTAssertTrue(row(app, "New mode two").waitForNonExistence(timeout: 4), "the deleted mode is gone")
        back(app)

        // Tags, and the first tag's own screen when there is one.
        tapRow(app, "Tags")
        expect(title(app, "Tags"), "the tags")
        shot("pages-tags")
        let firstTag = app.buttons.matching(NSPredicate(format: "label CONTAINS %@", "passage")).firstMatch
        if firstTag.waitForExistence(timeout: 3) {
            firstTag.tap()
            sleep(1)
            shot("pages-tag")
            back(app)
        }
        back(app)

        // The translation for new passages: the choice shows on the settings row.
        tapRow(app, "Translation for new passages")
        expect(title(app, "Translation for new passages"), "the translation page")
        shot("pages-translation")
        tapRow(app, "KJV")
        back(app)
        let translation = row(app, "Translation for new passages")
        expect(translation, "the translation row")
        XCTAssertEqual("KJV", translation.value as? String, "the chosen translation on its row")
        tapRow(app, "Translation for new passages")
        tapRow(app, "Automatic")
        back(app)

        // The log, behind developer mode.
        app.swipeUp()
        app.swipeUp()
        sleep(3)
        tapRow(app, "Developer mode")
        let number = app.staticTexts.matching(NSPredicate(format: "label BEGINSWITH %@", "Number ")).firstMatch
        expect(number, "the number puzzle")
        let shown = Int(number.label.dropFirst("Number ".count)) ?? -1
        let field = app.textFields.firstMatch
        field.tap()
        field.typeText(String((shown * 17) % 9999))
        app.buttons["Check"].tap()
        tapRow(app, "Log")
        expect(title(app, "Log"), "the log")
        shot("pages-log")
        back(app)
        app.swipeUp()
        sleep(3)
        tapRow(app, "Developer mode")
    }

    /// A row, named by its title and maybe more after it.
    @MainActor
    private func row(_ app: XCUIApplication, _ title: String) -> XCUIElement {
        // The account's "Log in" begins as the log's row does.
        app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@ AND label != %@", title, "Log in")).firstMatch
    }

    /// Waits for the row titled `title` and taps it.
    @MainActor
    private func tapRow(_ app: XCUIApplication, _ title: String) {
        let found = row(app, title)
        expect(found, "the row \(title)")
        found.tap()
    }

    /// A screen's title, shown in capitals.
    @MainActor
    private func title(_ app: XCUIApplication, _ text: String) -> XCUIElement {
        app.staticTexts.matching(NSPredicate(format: "label ==[c] %@", text)).firstMatch
    }

    /// Taps the back arrow at the top left.
    @MainActor
    private func back(_ app: XCUIApplication) {
        let arrow = app.buttons["Back"].firstMatch
        expect(arrow, "the back arrow")
        arrow.tap()
        sleep(1)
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
