import XCTest

/// Adds an ESV passage from the suggestions over the sample data (`scripts/mac.ps1 seed`; online)
/// and checks that the ESV's owner is named wherever its text shows: the picker, the passage list,
/// the editor, a test, and the whole notice in the settings. Saves a screenshot of each
/// (`scripts/mac.ps1 tour EsvTour`).
final class EsvTour: XCTestCase {
    private let credit = "ESV® · esv.org"

    @MainActor
    func testTheEsvsOwnerIsNamedWhereverItsTextShows() {
        continueAfterFailure = false
        let app = XCUIApplication()
        app.launchArguments = ["-AppleLanguages", "(en)"]
        app.launch()
        expect(app.buttons["Passages"], "home")
        app.buttons["Passages"].tap()
        expect(app.buttons["Add a passage"], "passage list")
        XCTAssertFalse(app.buttons[credit].exists, "no ESV passage yet, no credit")
        app.buttons["Add a passage"].tap()
        app.buttons["Recommended"].firstMatch.tap()
        expect(app.buttons["ESV"], "the translations")
        XCTAssertFalse(app.buttons[credit].exists, "no credit under another translation")
        app.buttons["ESV"].tap()
        expect(app.buttons[credit], "the picker's credit")
        sleep(3)
        shot("esv-picker")
        let choose = app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@", "Choose ")).firstMatch
        expect(choose, "a suggestion")
        choose.tap()
        let add = app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@", "Add ·")).firstMatch
        expect(add, "the add button")
        add.tap()

        let card = app.descendants(matching: .any).matching(NSPredicate(format: "label CONTAINS %@", " · ESV")).firstMatch
        for _ in 0..<12 where !(card.exists && card.isHittable) { app.swipeUp() }
        expect(card, "the passage in the list")
        for _ in 0..<12 where !app.buttons[credit].exists { app.swipeUp() }
        expect(app.buttons[credit], "the list's credit")
        shot("esv-list")
        for _ in 0..<12 where !card.isHittable { app.swipeDown() }
        card.tap()
        expect(app.buttons["Train this passage"], "the editor")
        expect(app.buttons[credit], "the editor's credit")
        shot("esv-editor")
        app.buttons["Train this passage"].tap()
        expect(app.buttons.matching(NSPredicate(format: "label ENDSWITH %@", "change the level")).firstMatch, "a test")
        expect(app.buttons[credit], "the test's credit")
        shot("esv-test")

        app.terminate()
        app.launch()
        expect(app.buttons["Settings"], "home again")
        app.buttons["Settings"].tap()
        let row = app.descendants(matching: .any).matching(NSPredicate(format: "label BEGINSWITH %@", "Copyright of the ESV")).firstMatch
        for _ in 0..<6 where !(row.exists && row.isHittable) { app.swipeUp() }
        expect(row, "the notice's row")
        sleep(2)
        row.tap()
        expect(app.staticTexts.matching(NSPredicate(format: "label CONTAINS %@", "2001 by Crossway")).firstMatch, "the notice")
        shot("esv-notice")
    }

    @MainActor
    private func expect(_ element: XCUIElement, _ awaited: String) {
        XCTAssertTrue(element.waitForExistence(timeout: 15), "No \(awaited)")
    }

    @MainActor
    private func shot(_ name: String) {
        sleep(1)
        guard let folder = ProcessInfo.processInfo.environment["SHOT_DIR"] else { return }
        try? XCUIScreen.main.screenshot().pngRepresentation.write(to: URL(fileURLWithPath: folder).appendingPathComponent("\(name).png"))
    }
}
