import XCTest

/// Opens the sign-in form from the settings' chip, signed out, and saves a screenshot of each step
/// into the folder named by `SHOT_DIR`. It checks that the email field names a broken email under
/// it and Send the code waits for a whole email, that Sign in with Apple and with Google are offered, and that the report
/// form offers the email field, not the account's box, while no one is signed in. It runs in either interface language, as the
/// app was left. Nothing is sent.
final class AccountTour: XCTestCase {
    @MainActor
    func testTheSignInFormChecksTheEmailAsItIsTyped() {
        continueAfterFailure = false
        let app = XCUIApplication()
        app.launchArguments = ["-AppleLanguages", "(en)"]
        app.launch()
        let settings = named(app.buttons, "Settings", "Налаштування")
        expect(settings, "home's settings button")
        settings.tap()
        let logIn = named(app.buttons, "Log in", "Увійти")
        expect(logIn, "the account chip")
        shot("account-settings")
        logIn.tap()
        let field = app.textFields["Email"]
        expect(field, "the sign-in form")
        let send = named(app.buttons, "Send the code", "Надіслати код")
        XCTAssertFalse(send.isEnabled)
        shot("account-sign-in")
        XCTAssertTrue(app.buttons["apple_sign_in"].exists, "Sign in with Apple under Send the code")
        XCTAssertTrue(app.buttons["apple_sign_in"].isEnabled)
        XCTAssertTrue(app.buttons["google_sign_in"].exists, "Sign in with Google beside it")
        XCTAssertTrue(app.buttons["google_sign_in"].isEnabled)

        field.tap()
        field.typeText("reader@example")
        expect(named(app.staticTexts, "An email looks like name@example.com.", "Email має вигляд name@example.com."), "the email's rule")
        XCTAssertFalse(send.isEnabled)
        shot("account-sign-in-broken")
        field.typeText(".com")
        XCTAssertTrue(send.isEnabled)
        shot("account-sign-in-typed")

        named(app.buttons, "Back", "Назад").tap()
        expect(logIn, "the settings again")
        named(app.buttons, "Report a problem or a wish", "Повідомити про проблему чи побажання").tap()
        expect(app.textFields.firstMatch, "the report form's email field")
        XCTAssertFalse(app.buttons["report_account_box"].exists)
    }

    /// The first of `elements` labelled with one of `labels`, the same words in each language.
    @MainActor
    private func named(_ elements: XCUIElementQuery, _ labels: String...) -> XCUIElement {
        elements.matching(NSPredicate(format: "label IN %@", labels)).firstMatch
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
