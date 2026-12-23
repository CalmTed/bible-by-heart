import XCTest

/// Makes the parts that open, close and move do so, over sample use with sample messages
/// (`SEED_MESSAGES`), and saves a few screenshots of each on its way into the folder named by
/// `SHOT_DIR`: a message closed on home, another order, a search and a filter in the passage list,
/// the repeat and a new tag in the editor; a train mode added and deleted, and words put back from
/// the bank. It checks where everything stands at the end.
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

    @MainActor
    func testADeletedModeFoldsOut() {
        continueAfterFailure = false
        let app = XCUIApplication()
        app.launchArguments = ["-AppleLanguages", "(en)"]
        app.launch()
        expect(app.buttons["Settings"], "home")
        app.buttons["Settings"].tap()
        let modes = app.descendants(matching: .any).matching(NSPredicate(format: "label BEGINSWITH 'Train modes'")).firstMatch
        expect(modes, "the settings")
        modes.tap()
        let add = app.buttons["Add a mode"]
        expect(add, "the train modes")
        let edits = app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Edit: '"))
        let before = edits.count
        burst("mode-added") { add.tap() }
        XCTAssertEqual(before + 1, edits.count, "the mode is there")
        edits.element(boundBy: 0).tap()
        expect(app.textFields.firstMatch, "the mode's editor")
        app.swipeUp()
        app.buttons["Delete mode"].firstMatch.tap()
        sleep(1)
        burst("mode-deleted") {
            app.buttons.matching(NSPredicate(format: "label == 'Delete mode'")).element(boundBy: 1).tap()
        }
        XCTAssertEqual(before, edits.count, "the deleted mode is gone")
    }

    @MainActor
    func testAWordPutBackFreesItsPlaceInTheBank() {
        continueAfterFailure = false
        let app = XCUIApplication()
        app.launchArguments = ["-AppleLanguages", "(en)"]
        app.launch()
        expect(app.buttons["Passages"], "home")
        app.buttons["Passages"].tap()
        let search = app.textFields["Search"]
        expect(search, "passage list")
        search.tap()
        search.typeText("Psalm 23")
        let card = app.descendants(matching: .any).matching(NSPredicate(format: "label BEGINSWITH 'Psalm 23:1-3'")).firstMatch
        expect(card, "the passage")
        card.tap()
        expect(app.buttons["Train this passage"], "the editor")
        app.buttons["Train this passage"].tap()
        let chip = app.buttons.matching(NSPredicate(format: "label ENDSWITH 'change the level'")).firstMatch
        expect(chip, "the test")
        chip.tap()
        expect(app.buttons["Level 3"], "the levels")
        app.buttons["Level 3"].tap()
        sleep(2)
        for i in 0..<3 {
            guard let word = missingWord(app) else { return XCTFail("no gap to fill") }
            let piece = app.buttons[word].firstMatch
            expect(piece, "\(word) in the bank")
            let count = app.buttons.count
            burst("bank-\(i)") { piece.tap() }
            XCTAssertLessThan(app.buttons.count, count, "\(word) left the bank")
        }
    }

    /// The first word of the passage the test's text lacks: where the two part.
    @MainActor
    private func missingWord(_ app: XCUIApplication) -> String? {
        let sentences = [
            "The LORD is my shepherd; I shall not want.",
            "He maketh me to lie down in green pastures: he leadeth me beside the still waters.",
            "He restoreth my soul: he leadeth me in the paths of righteousness for his name's sake.",
        ]
        let shown = app.staticTexts.allElementsBoundByIndex.map { $0.label.split(separator: " ").map { String($0) } }
        let labels = shown.filter { $0.count > 5 }
        var best: (same: Int, word: String)?
        for first in sentences.indices {
            let words = sentences[first...].joined(separator: " ").split(separator: " ").map { String($0) }
            for label in labels {
                let same = zip(words, label).prefix { $0 == $1 }.count
                if same < words.count, same > best?.same ?? 0 { best = (same, words[same]) }
            }
        }
        return best?.word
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
