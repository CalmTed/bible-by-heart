import Core
import XCTest

final class AppLanguageTest: XCTestCase {
    func testAUkrainianPhoneOpensInUkrainian() {
        XCTAssertEqual(.ukrainian, AppLanguage.forPhone("uk"))
    }

    func testARussianPhoneOpensInUkrainianNotEnglish() {
        XCTAssertEqual(.ukrainian, AppLanguage.forPhone("ru"))
    }

    func testEveryOtherPhoneOpensInEnglish() {
        for code in ["en", "de", "pl", "be", ""] { XCTAssertEqual(.english, AppLanguage.forPhone(code), code) }
    }

    func testAPhoneNamingNoLanguageOpensInEnglish() {
        XCTAssertEqual(.english, AppLanguage.forPhone(nil))
    }

    func testTheLanguageCodeIsReadWithoutRegardToCase() {
        XCTAssertEqual(.ukrainian, AppLanguage.forPhone("RU"))
    }

    func testTheLanguageChosenInSettingsWinsOverThePhones() {
        XCTAssertEqual(.english, AppLanguage.current(chosen: .english, phoneLanguage: "uk"))
        XCTAssertEqual(.ukrainian, AppLanguage.current(chosen: .ukrainian, phoneLanguage: "en"))
    }

    func testWithNoneChosenThePhoneDecides() {
        XCTAssertEqual(.ukrainian, AppLanguage.current(chosen: nil, phoneLanguage: "ru"))
    }
}
