import XCTest

/// Text shared from another app opens the passage editor with what it carried: once through the
/// app's share link, the way the share extension opens the app, and once through the share sheet
/// itself, the log page's, with Bible by Heart picked in it. The translation chip is looked at in
/// the screenshot: VoiceOver reads it as "Change translation", without the name. Saves screenshots into the folder
/// named by `SHOT_DIR`. Nothing is saved. With `TOUR_LANGUAGE` "uk" the phone speaks Ukrainian,
/// and so does the app.
final class ShareTour: XCTestCase {
    private struct Words {
        let settings: String
        let developerMode: String
        let number: String
        let check: String
        let log: String
        let exportLog: String
        let chooseAddress: String
        let back: String
    }

    private static let english = Words(
        settings: "Settings", developerMode: "Developer mode", number: "Number ", check: "Check", log: "Log",
        exportLog: "Export log", chooseAddress: "Choose the address", back: "Back")
    private static let ukrainian = Words(
        settings: "Налаштування", developerMode: "Режим розробника", number: "Число ", check: "Перевірити", log: "Лог",
        exportLog: "Експортувати лог", chooseAddress: "Обрати адресу", back: "Назад")

    private var uk: Bool { ProcessInfo.processInfo.environment["TOUR_LANGUAGE"] == "uk" }
    private var words: Words { uk ? Self.ukrainian : Self.english }

    @MainActor
    func testASharedVerseOpensTheEditorWithItsAddressAndText() throws {
        guard #available(iOS 16.4, *) else { throw XCTSkip("opening a link from a test needs iOS 16.4") }
        continueAfterFailure = false
        let app = XCUIApplication()
        app.launchArguments = ["-AppleLanguages", uk ? "(uk)" : "(en)"]
        app.launch()
        expect(app.buttons[words.settings], "home")
        let shared = "“For God so loved the world, that he gave his only Son.”\n\nJohn 3:16 ESV\n\nhttps://www.bible.com/bible/59/JHN.3.16"
        var link = URLComponents()
        link.scheme = "bbh"
        link.host = "share"
        link.percentEncodedQuery =
            "text="
            + (shared.addingPercentEncoding(
                withAllowedCharacters: CharacterSet(charactersIn: "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789")) ?? "")
        app.open(try XCTUnwrap(link.url))
        expect(containing(app, "John 3:16"), "the editor's address")
        expect(containing(app, "For God so loved the world, that he gave his only Son."), "the editor's text, cleaned")
        XCTAssertFalse(containing(app, "bible.com").exists, "the link is cut off")
        shot("share-link")
    }

    @MainActor
    func testTheShareSheetOffersTheAppAndOpensTheEditor() {
        continueAfterFailure = false
        let app = XCUIApplication()
        app.launchArguments = ["-AppleLanguages", uk ? "(uk)" : "(en)"]
        app.launch()
        let open = app.buttons[words.settings]
        expect(open, "home")
        open.tap()
        expect(title(app, words.settings), "settings")
        app.swipeUp()
        app.swipeUp()
        sleep(3)
        // The log shows in developer mode, turned on here when it is off.
        let turnedOn = !row(app, words.log).exists
        if turnedOn {
            tapRow(app, words.developerMode)
            let number = app.staticTexts.matching(NSPredicate(format: "label BEGINSWITH %@", words.number)).firstMatch
            expect(number, "the number puzzle")
            let shown = Int(number.label.dropFirst(words.number.count)) ?? -1
            let field = app.textFields.firstMatch
            field.tap()
            field.typeText(String((shown * 17) % 9999))
            app.buttons[words.check].tap()
        }
        tapRow(app, words.log)
        expect(title(app, words.log), "the log")
        tapRow(app, words.exportLog)
        let target = app.descendants(matching: .any).matching(NSPredicate(format: "label == %@", "Bible by Heart")).firstMatch
        expect(target, "Bible by Heart in the share sheet")
        shot("share-sheet")
        target.tap()
        // The log carries no address, so the editor asks for one first; its title is a button.
        let chooseAddress = app.buttons.matching(NSPredicate(format: "label ==[c] %@", words.chooseAddress)).firstMatch
        expect(chooseAddress, "the editor of a passage without an address")
        shot("share-sheet-editor")
        // Developer mode is left as it was.
        guard turnedOn else { return }
        back(app)
        back(app)
        app.swipeUp()
        app.swipeUp()
        sleep(3)
        tapRow(app, words.developerMode)
    }

    /// Any element whose label or value holds `text`.
    @MainActor
    private func containing(_ app: XCUIApplication, _ text: String) -> XCUIElement {
        app.descendants(matching: .any).matching(NSPredicate(format: "label CONTAINS %@ OR value CONTAINS %@", text, text)).firstMatch
    }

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
        let arrow = app.buttons[words.back].firstMatch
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
