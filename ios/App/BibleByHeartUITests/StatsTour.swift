import XCTest

/// Walks through the stats screens with sample use on the phone (`scripts/mac.ps1 seed <months>`
/// first) and saves a screenshot of each into the folder named by `SHOT_DIR`: home and a day tapped
/// on its heatmap, the stats from top
/// to bottom, the calendar and the month before it, and a day trained, then the day before it by a
/// swipe. It checks that each screen opens and that a swipe turns the day. With `TOUR_LANGUAGE`
/// "uk" the phone speaks Ukrainian, and so does the app.
final class StatsTour: XCTestCase {
    @MainActor
    func testTheStatsScreensShowTheSampleUse() {
        continueAfterFailure = false
        let app = XCUIApplication()
        let uk = ProcessInfo.processInfo.environment["TOUR_LANGUAGE"] == "uk"
        let words = uk ? Self.ukrainian : Self.english
        app.launchArguments = ["-AppleLanguages", uk ? "(uk)" : "(en)"]
        app.launch()
        let stats = app.buttons[words.stats]
        expect(stats, "home")
        sleep(2)
        shot("home")
        // A heatmap on home (enough days trained) is one element too: a tap on a trained day opens it.
        let days = app.otherElements[words.days]
        if days.exists {
            let opened = title(app, words.day)
            for column in (0..<7).reversed() where !opened.exists {
                days.coordinate(withNormalizedOffset: CGVector(dx: 0.2 + Double(column) * 0.1, dy: 0.75)).tap()
            }
            expect(opened, "a day tapped on home")
            shot("home-day")
            app.coordinate(withNormalizedOffset: CGVector(dx: 0, dy: 0.5))
                .press(forDuration: 0.1, thenDragTo: app.coordinate(withNormalizedOffset: CGVector(dx: 0.9, dy: 0.5)))
            expect(stats, "home again")
            sleep(1)
        }
        stats.tap()
        expect(title(app, words.stats), "stats")
        sleep(3)
        shot("stats-1")
        for page in 2...4 {
            app.swipeUp()
            shot("stats-\(page)")
        }
        app.swipeDown()
        app.swipeDown()
        app.swipeDown()
        app.buttons[words.calendar].tap()
        expect(title(app, words.calendar), "calendar")
        shot("calendar")
        let before = app.buttons[words.monthBefore]
        if before.isEnabled {
            before.tap()
            shot("calendar-before")
            app.buttons[words.monthAfter].tap()
        }

        // The month's days are one element: its trained days are tapped from the last one back
        // until a day opens.
        let month = app.otherElements.matching(NSPredicate(format: "label CONTAINS %@", words.trainedOn)).firstMatch
        expect(month, "the month's days")
        let dayTitle = title(app, words.day)
        for row in (0..<6).reversed() {
            for column in (0..<7).reversed() where !dayTitle.exists {
                month.coordinate(withNormalizedOffset: CGVector(dx: (Double(column) + 0.5) / 7, dy: (Double(row) + 0.5) / 6)).tap()
            }
        }
        expect(dayTitle, "a day")
        sleep(2)
        shot("day")
        app.swipeUp()
        shot("day-lower")
        app.swipeDown()
        let date = app.staticTexts.element(boundBy: 2).label
        app.swipeRight()
        sleep(2)
        shot("day-before")
        XCTAssertNotEqual(date, app.staticTexts.element(boundBy: 2).label, "a swipe turns to the day before")
    }

    private struct Words {
        let stats: String
        let days: String
        let calendar: String
        let monthBefore: String
        let monthAfter: String
        let trainedOn: String
        let day: String
    }

    private static let english = Words(
        stats: "Stats", days: "Days trained, deeper for more", calendar: "Calendar", monthBefore: "Month before", monthAfter: "Month after",
        trainedOn: "trained on",
        day: "Day statistics")
    private static let ukrainian = Words(
        stats: "Статистика", days: "Дні тренувань, темніші — більше", calendar: "Календар", monthBefore: "Попередній місяць",
        monthAfter: "Наступний місяць",
        trainedOn: "тренування:", day: "Статистика дня")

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
