import XCTest

/// Opens the settings from home and saves a screenshot of each step into the folder named by
/// `SHOT_DIR`: the page from top to bottom, the dark theme, the swipe tag's choice, developer mode
/// turned on through its number puzzle, and the page in Ukrainian. It checks that a theme and a
/// language chosen build the app again with the settings still open, and that the right answer
/// shows the developer group. It puts the theme, the language and developer mode back as they were.
final class SettingsTour: XCTestCase {
    @MainActor
    func testTheSettingsChangeTheLookAndOpenTheDeveloperGroup() {
        continueAfterFailure = false
        let app = XCUIApplication()
        app.launchArguments = ["-AppleLanguages", "(en)"]
        app.launch()
        let open = app.buttons["Settings"]
        expect(open, "home's settings button")
        open.tap()
        expect(title(app, "Settings"), "settings")
        shot("settings-1")

        // Anonymous statistics are off until turned on, and a tap turns them off again.
        let statistics = row(app, "Anonymous statistics")
        expect(statistics, "the switch of anonymous statistics")
        XCTAssertFalse(statistics.isSelected, "statistics are off at first")
        statistics.tap()
        XCTAssertTrue(statistics.isSelected, "statistics turned on")
        shot("settings-statistics")
        statistics.tap()
        XCTAssertFalse(statistics.isSelected, "statistics turned off")
        app.swipeUp()
        shot("settings-2")
        app.swipeUp()
        shot("settings-3")
        app.swipeDown()
        app.swipeDown()
        app.swipeDown()

        // A theme chosen builds the app again in it, with the settings still open.
        app.buttons["Dark"].tap()
        expect(title(app, "Settings"), "settings in the dark theme")
        shot("settings-dark")
        app.buttons["System"].tap()
        expect(title(app, "Settings"), "settings in the system's theme")

        let swipeTag = row(app, "A swipe on a passage tags it")
        expect(swipeTag, "the swipe tag's row")
        swipeTag.tap()
        expect(app.buttons["+ New tag"], "the swipe tag's choice")
        shot("settings-swipe-tag")
        app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.12)).tap()

        app.swipeUp()
        app.swipeUp()
        let developerMode = row(app, "Developer mode")
        expect(developerMode, "the developer mode row")
        // A tap while the page still glides only stops it.
        sleep(3)
        developerMode.tap()
        let number = app.staticTexts.matching(NSPredicate(format: "label BEGINSWITH %@", "Number ")).firstMatch
        expect(number, "the number puzzle")
        let shown = Int(number.label.dropFirst("Number ".count)) ?? -1
        let field = app.textFields.firstMatch
        field.tap()
        field.typeText(String((shown * 17) % 9999))
        shot("settings-puzzle")
        app.buttons["Check"].tap()
        let resetAll = row(app, "Reset all")
        expect(resetAll, "the developer group")
        app.swipeUp()
        shot("settings-developer")

        // The question before the first sync, as tried from here: Not now only goes back.
        row(app, "The question before the first sync").tap()
        let question = app.staticTexts.matching(NSPredicate(format: "label ==[c] %@", "Keep your passages in your account?")).firstMatch
        expect(question, "the question before the first sync")
        shot("settings-sync-question")
        app.buttons["Not now"].tap()
        expect(resetAll, "the settings after the question")

        // The same question on a phone that holds another account's passages, with a sample of three changes.
        row(app, "The question with another account's passages").tap()
        let whose = app.staticTexts.matching(NSPredicate(format: "label ==[c] %@", "Whose passages are on this phone?")).firstMatch
        expect(whose, "the question about another account's passages")
        shot("settings-sync-question-other")
        app.buttons["Not now"].tap()
        expect(resetAll, "the settings after the second question")

        // Good Friday set by hand builds the app again in red, with the crown of thorns on home.
        setSeason(app, "2027-03-26")
        expect(row(app, "Look on a date"), "the settings in Good Friday's look")
        shot("settings-red")
        back(app)
        expect(app.buttons["Train"].firstMatch, "home on Good Friday")
        sleep(2)
        shot("home-red")
        open.tap()
        expect(title(app, "Settings"), "settings after Good Friday's home")
        for _ in 0..<4 { app.swipeUp() }
        sleep(3)
        // The Saturday: the closed tomb, still in red.
        setSeason(app, "2027-03-27")
        back(app)
        expect(app.buttons["Train"].firstMatch, "home on Holy Saturday")
        sleep(2)
        shot("home-closed-tomb")
        open.tap()
        expect(title(app, "Settings"), "settings after Holy Saturday's home")
        for _ in 0..<4 { app.swipeUp() }
        sleep(3)
        // Easter Monday: the open tomb, in the usual colors again.
        setSeason(app, "2027-03-29")
        back(app)
        expect(app.buttons["Train"].firstMatch, "home on Easter Monday")
        sleep(2)
        shot("home-tomb")
        open.tap()
        expect(title(app, "Settings"), "settings after Easter Monday's home")
        for _ in 0..<4 { app.swipeUp() }
        sleep(3)
        setSeason(app, "")
        // The app is built again; a tap before it settles is lost.
        sleep(3)

        // Sync now says how it ended: on the simulator no one is signed in.
        row(app, "Sync now").tap()
        expect(app.staticTexts["Sync stopped: not signed in"], "the end of the sync")
        shot("settings-sync-now")

        // A try row opens home celebrating a sample milestone, on top of the settings.
        row(app, "Celebration on home").tap()
        expect(app.buttons["Train"].firstMatch, "home celebrating")
        sleep(2)
        shot("settings-try-home")
        back(app)
        expect(resetAll, "the settings again")

        app.swipeDown()
        let save = row(app, "Save backup")
        expect(save, "the save backup row")
        sleep(3)
        save.tap()
        sleep(3)
        shot("settings-backup-share")
        if app.buttons["Close"].exists { app.buttons["Close"].tap() } else { app.swipeDown() }
        sleep(1)

        app.swipeUp()
        sleep(3)
        developerMode.tap()
        XCTAssertTrue(resetAll.waitForNonExistence(timeout: 4), "developer mode off hides the developer group")

        app.swipeDown()
        app.swipeDown()
        let language = row(app, "Language")
        expect(language, "the language row")
        language.tap()
        app.buttons["Українська"].tap()
        expect(title(app, "Налаштування"), "settings in Ukrainian")
        shot("settings-uk")
        row(app, "Мова").tap()
        app.buttons["Як у телефоні"].tap()
        expect(title(app, "Settings"), "settings in the phone's language")
    }

    /// Sets the day whose season the app shows in the developer group; empty for today.
    @MainActor
    private func setSeason(_ app: XCUIApplication, _ day: String) {
        let season = row(app, "Look on a date")
        expect(season, "the season's row")
        season.tap()
        let field = app.textFields.firstMatch
        expect(field, "the season's field")
        let typed = field.value as? String ?? ""
        field.tap()
        if typed.count == 10 { field.typeText(String(repeating: XCUIKeyboardKey.delete.rawValue, count: 10)) }
        field.typeText(day)
        app.buttons["Show"].tap()
        XCTAssertTrue(app.buttons["Show"].waitForNonExistence(timeout: 8), "the season's dialog closes")
        sleep(2)
    }

    /// No screen here has an arrow back: the swipe from the screen's edge goes back.
    @MainActor
    private func back(_ app: XCUIApplication) {
        app.coordinate(withNormalizedOffset: CGVector(dx: 0, dy: 0.5))
            .press(forDuration: 0.05, thenDragTo: app.coordinate(withNormalizedOffset: CGVector(dx: 0.9, dy: 0.5)))
    }

    /// A settings row, named by its title and maybe a line after it.
    @MainActor
    private func row(_ app: XCUIApplication, _ title: String) -> XCUIElement {
        // The account's "Log in" begins as the log's row does.
        app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@ AND label != %@", title, "Log in")).firstMatch
    }

    /// A screen's title, shown in capitals.
    @MainActor
    private func title(_ app: XCUIApplication, _ text: String) -> XCUIElement {
        app.staticTexts.matching(NSPredicate(format: "label ==[c] %@", text)).firstMatch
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
