import XCTest

/// Saves the App Store's screenshots into the folder named by `SHOT_DIR` (`scripts/mac.ps1 store`,
/// which puts sample use on the simulator first), named in the order the listing shows them: home,
/// the passages, one passage, the same passage trained at two levels, the stats and the calendar.
/// With `TOUR_LANGUAGE` "uk" the phone speaks Ukrainian, and so does the app.
final class StoreShots: XCTestCase {
    @MainActor
    func testTheStoreListingsScreens() {
        continueAfterFailure = false
        let app = XCUIApplication()
        let uk = ProcessInfo.processInfo.environment["TOUR_LANGUAGE"] == "uk"
        let words = uk ? Self.ukrainian : Self.english
        app.launchArguments = ["-AppleLanguages", uk ? "(uk)" : "(en)"]
        app.launch()
        let passages = app.buttons[words.passages]
        expect(passages, "home")
        // The entrance and the bars of the week.
        sleep(3)
        shot("1-home")

        passages.tap()
        let passage = app.descendants(matching: .any).matching(NSPredicate(format: "label BEGINSWITH %@", words.passage)).firstMatch
        expect(passage, "the passage in the list")
        shot("2-passages")

        passage.tap()
        let train = app.buttons[words.train]
        expect(train, "the passage's own screen")
        shot("3-passage")

        train.tap()
        let levelChip = app.buttons.matching(NSPredicate(format: "label ENDSWITH %@", words.changeLevel)).firstMatch
        expect(levelChip, "training")
        ask(at: 1, app, levelChip, words)
        shot("4-level-1")
        ask(at: 3, app, levelChip, words)
        // The words it takes out are picked anew each time; a text that still begins shows the level best.
        let beginning = app.descendants(matching: .any).matching(NSPredicate(format: "label BEGINSWITH %@", words.beginning)).firstMatch
        for _ in 0..<8 where !beginning.exists {
            ask(at: 1, app, levelChip, words)
            ask(at: 3, app, levelChip, words)
        }
        shot("5-level-3")

        app.buttons[words.leaveTraining].tap()
        let leave = app.buttons[words.leave]
        if leave.waitForExistence(timeout: 3) { leave.tap() }
        let back = app.buttons[words.back]
        for _ in 0..<3 where !passages.exists {
            if back.waitForExistence(timeout: 5) { back.tap() }
            sleep(1)
        }
        app.buttons[words.stats].tap()
        let calendar = app.buttons[words.calendar]
        expect(calendar, "stats")
        sleep(3)
        shot("6-stats")
        calendar.tap()
        expect(app.buttons[words.monthBefore], "calendar")
        sleep(1)
        shot("7-calendar")
    }

    /// Has the open test asked at `level`, through the level chip's sheet.
    @MainActor
    private func ask(at level: Int, _ app: XCUIApplication, _ chip: XCUIElement, _ words: Words) {
        let name = "\(words.level) \(level)"
        if chip.label.hasPrefix(name + ",") { return }
        chip.tap()
        let step = app.buttons[name]
        expect(step, "the step of level \(level)")
        step.tap()
        let asked = app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@ AND label ENDSWITH %@", name, words.changeLevel))
            .firstMatch
        expect(asked, "a test of level \(level)")
        sleep(1)
    }

    private struct Words {
        let passages: String
        let passage: String
        let beginning: String
        let train: String
        let level: String
        let changeLevel: String
        let leaveTraining: String
        let leave: String
        let back: String
        let stats: String
        let calendar: String
        let monthBefore: String
    }

    private static let english = Words(
        passages: "Passages", passage: "John 3:16", beginning: "For God", train: "Train this passage", level: "Level",
        changeLevel: "change the level",
        leaveTraining: "Leave the training", leave: "Leave", back: "Back", stats: "Stats", calendar: "Calendar",
        monthBefore: "Month before")
    private static let ukrainian = Words(
        passages: "Уривки", passage: "Івана 3:16", beginning: "Бо так", train: "Тренувати цей уривок", level: "Рівень",
        changeLevel: "змінити рівень",
        leaveTraining: "Вийти з тренування", leave: "Вийти", back: "Назад", stats: "Статистика", calendar: "Календар",
        monthBefore: "Попередній місяць")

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
