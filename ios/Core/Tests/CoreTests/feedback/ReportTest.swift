import Core
import XCTest

final class ReportTest: XCTestCase {
    private func write(
        text: String = "The level screen froze",
        screen: String = "home",
        appVersion: String = "0.3.19",
        systemVersion: String = "17.5.1",
        email: String? = nil
    ) throws -> Report {
        try Report.write(text: text, email: email, screen: screen, appVersion: appVersion, systemVersion: systemVersion, now: 42)
    }

    func testAReportKeepsItsTrimmedTextAndWhereItWasWritten() throws {
        let report = try write(text: "  The level screen froze\n")
        XCTAssertEqual("The level screen froze", report.text)
        XCTAssertEqual("home", report.screen)
        XCTAssertEqual("0.3.19", report.appVersion)
        XCTAssertEqual("17.5.1", report.systemVersion)
        XCTAssertEqual(42, report.createdAt)
    }

    func testAReportCarriesNoEmailUnlessOneIsGiven() throws {
        XCTAssertNil(try write().email)
        XCTAssertEqual("someone@example.com", try write(email: " someone@example.com\n").email)
    }

    func testAnEmailTheApiWouldRefuseIsNotAReport() throws {
        for email in ["", "someone", "someone@", "@example.com", "some one@example.com", "a@b.c", "a@b..com", "ім'я@приклад.укр"] {
            XCTAssertThrowsError(try write(email: email), email)
        }
        let longest = String(repeating: "a", count: 64) + "@" + String(repeating: "b", count: Report.emailMax - 69) + ".com"
        XCTAssertEqual(Report.emailMax, try write(email: longest).email?.count)
        XCTAssertThrowsError(try write(email: "a" + longest))
        XCTAssertEqual("o'brien+bbh@mail.example.com", try write(email: "o'brien+bbh@mail.example.com").email)
    }

    func testEveryReportHasItsOwnUuid() throws {
        let first = try write()
        let second = try write()
        XCTAssertNotEqual(first.id, second.id)
        XCTAssertEqual(36, first.id.count)
    }

    func testAnEmptyOrTooLongTextIsNotAReport() throws {
        XCTAssertThrowsError(try write(text: " \n "))
        XCTAssertThrowsError(try write(text: String(repeating: "a", count: Report.textMax + 1)))
        XCTAssertEqual(Report.textMax, try write(text: String(repeating: "я", count: Report.textMax)).text.utf16.count)
        XCTAssertThrowsError(try write(text: String(repeating: "🙂", count: Report.textMax / 2 + 1)), "counted as the API counts")
    }

    func testTheScreenIsAPlainName() throws {
        XCTAssertThrowsError(try write(screen: "home screen"))
        XCTAssertThrowsError(try write(screen: ""))
        XCTAssertEqual("onboarding.picker", try write(screen: "onboarding.picker").screen)
    }

    func testVersionsAreCutToWhatTheApiReads() throws {
        let report = try write(appVersion: "0.3.19 (debug)", systemVersion: "8.1.0 Go edition, long name")
        XCTAssertEqual("0.3.19debug", report.appVersion)
        XCTAssertEqual("8.1.0Goeditionlo", report.systemVersion)
        XCTAssertEqual("0.3.19+build-1", try write(appVersion: "0.3.19+build-1").appVersion)
    }

    func testAVersionWithNothingReadableIsSentAsUnknown() throws {
        let report = try write(appVersion: "", systemVersion: "Вишня")
        XCTAssertEqual(Report.unknownVersion, report.appVersion)
        XCTAssertEqual(Report.unknownVersion, report.systemVersion)
    }
}
