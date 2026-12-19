import XCTest

/// Trains one passage of several sentences in the sample data (`scripts/mac.ps1 seed`), answering
/// right, and looks back at each test: once done it shows the passage's whole text, whatever part
/// was asked, and stays on it until Continue when that was only a part. Saves a screenshot of
/// each test asked, waiting and looked back at (`scripts/mac.ps1 tour`).
final class TrainingTour: XCTestCase {
    private let address = "Psalm 23:1-3"
    private let sentences = [
        "The LORD is my shepherd; I shall not want.",
        "He maketh me to lie down in green pastures: he leadeth me beside the still waters.",
        "He restoreth my soul: he leadeth me in the paths of righteousness for his name's sake.",
    ]

    @MainActor
    func testATestLookedBackAtShowsTheWholeText() {
        continueAfterFailure = false
        let app = XCUIApplication()
        app.launch()
        let passages = app.buttons["Passages"]
        expect(passages, "home")
        passages.tap()
        let search = app.textFields["Search"]
        expect(search, "passage list")
        search.tap()
        search.typeText("Psalm 23")
        let card = app.descendants(matching: .any).matching(NSPredicate(format: "label BEGINSWITH %@", address)).firstMatch
        expect(card, "the passage")
        card.tap()
        let train = app.buttons["Train this passage"]
        expect(train, "the passage's editor")
        train.tap()
        let chip = app.buttons.matching(NSPredicate(format: "label ENDSWITH %@", "change the level")).firstMatch
        expect(chip, "the first test")

        let whole = sentences.joined(separator: " ")
        var waited = 0
        for (test, level) in [(1, 1), (2, 4)] {
            expect(chip, "test \(test)")
            ask(at: level, app, chip)
            // A typed test is asked under its address, so typing alone ends it.
            for _ in 0..<12 where level == 4 && !app.staticTexts["Type the passage"].exists {
                ask(at: 1, app, chip)
                ask(at: 4, app, chip)
            }
            shot("training-\(test)-asked")
            if level == 4 { typeRight(app) } else { answerRight(app) }
            sleep(2)
            let goOn = app.buttons["Continue"]
            let shown = app.staticTexts.matching(NSPredicate(format: "label == %@", whole)).firstMatch
            if goOn.exists {
                shot("training-\(test)-waits")
                XCTAssertTrue(shown.exists, "the whole text of test \(test) before Continue")
                XCTAssertEqual(0, app.keyboards.count, "the keyboard closed")
                goOn.tap()
                sleep(1)
                waited += 1
            }
            app.swipeRight()
            let back = app.buttons["Back to the test"]
            expect(back, "the test looked back at")
            shot("training-\(test)-done")
            XCTAssertTrue(shown.exists, "the whole text of test \(test)")
            back.tap()
            sleep(1)
        }
        XCTAssertGreaterThan(waited, 0, "a test of a part waits for Continue")
    }

    /// The first finished training asks how far levels rise by themselves; the choice puts the
    /// question away and shows in the settings. Needs data seeded anew: it is asked once.
    @MainActor
    func testTheFinishScreenAsksHowFarLevelsRise() {
        continueAfterFailure = false
        let app = XCUIApplication()
        app.launch()
        let passages = app.buttons["Passages"]
        expect(passages, "home")
        passages.tap()
        let search = app.textFields["Search"]
        expect(search, "passage list")
        search.tap()
        search.typeText("Psalm 23")
        let card = app.descendants(matching: .any).matching(NSPredicate(format: "label BEGINSWITH %@", address)).firstMatch
        expect(card, "the passage")
        card.tap()
        let train = app.buttons["Train this passage"]
        expect(train, "the passage's editor")
        train.tap()
        let chip = app.buttons.matching(NSPredicate(format: "label ENDSWITH %@", "change the level")).firstMatch
        let done = app.staticTexts.matching(NSPredicate(format: "label ==[c] %@", "Well done")).firstMatch
        for _ in 0..<6 where !done.exists {
            expect(chip, "a test")
            ask(at: 1, app, chip)
            answerRight(app)
            sleep(2)
            let goOn = app.buttons["Continue"]
            if goOn.exists && !done.exists { goOn.tap() }
            sleep(1)
        }
        let question = app.staticTexts["How far should levels rise by themselves?"]
        expect(question, "the question")
        shot("level-target-asked")
        app.swipeUp()
        shot("level-target-choices")
        app.buttons["Word by word · up to level 4"].tap()
        XCTAssertTrue(question.waitForNonExistence(timeout: 8), "the question goes once answered")
        shot("level-target-chosen")
        app.buttons["Continue"].tap()
        for _ in 0..<3 where !app.buttons["Settings"].exists {
            app.buttons["Back"].firstMatch.tap()
            sleep(1)
        }
        app.buttons["Settings"].tap()
        let row = app.descendants(matching: .any).matching(NSPredicate(format: "label CONTAINS %@", "Up to which level")).firstMatch
        expect(row, "the setting")
        shot("level-target-setting")
        row.tap()
        expect(
            app.descendants(matching: .any).matching(NSPredicate(format: "label BEGINSWITH %@", "Word by word")).firstMatch, "the choice")
        shot("level-target-dialog")
    }

    /// Has the open test asked at `level`, through the level chip's sheet.
    @MainActor
    private func ask(at level: Int, _ app: XCUIApplication, _ chip: XCUIElement) {
        if chip.label.hasPrefix("Level \(level),") { return }
        chip.tap()
        let step = app.buttons["Level \(level)"]
        expect(step, "the step of level \(level)")
        step.tap()
        sleep(1)
    }

    /// Types the asked sentences: from the one after the quiet text over the field until the field closes.
    @MainActor
    private func typeRight(_ app: XCUIApplication) {
        let field = app.textViews.firstMatch
        expect(field, "the field")
        field.tap()
        let before = app.staticTexts.matching(NSPredicate(format: "label ENDSWITH %@", " …")).allElementsBoundByIndex.map(\.label)
        let over = before.compactMap { label in sentences.firstIndex { label.hasSuffix($0 + " …") } }.first
        let first = over.map { $0 + 1 } ?? 0
        for (i, sentence) in sentences[first...].enumerated() {
            app.typeText((i == 0 ? "" : " ") + sentence)
            sleep(1)
            if !app.staticTexts["Type the passage"].exists || app.keyboards.count == 0 { return }
        }
    }

    /// Taps the right answer of a level 1 test: the passage's address, or its own text.
    @MainActor
    private func answerRight(_ app: XCUIApplication) {
        let right = app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@", address)).firstMatch
        if right.exists { return right.tap() }
        for button in app.buttons.allElementsBoundByIndex {
            let text = button.label.trimmingCharacters(in: CharacterSet(charactersIn: "."))
            if text.count > 20, sentences.joined(separator: " ").contains(text) { return button.tap() }
        }
        shot("failed-no-right-answer")
        XCTFail("no right answer to tap")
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
        // Lets the next test slide in first.
        sleep(1)
        guard let dir = ProcessInfo.processInfo.environment["SHOT_DIR"] else { return }
        let png = XCUIScreen.main.screenshot().pngRepresentation
        try? png.write(to: URL(fileURLWithPath: dir).appendingPathComponent("\(name).png"))
    }
}
