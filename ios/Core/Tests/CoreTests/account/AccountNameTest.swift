import Core
import XCTest

final class AccountNameTest: XCTestCase {
    func testEveryAccountIsShownAsAndroidShowsIt() throws {
        for testCase in try Fixtures.cases("account-names") {
            let title = try testCase.string("title")
            let email = try testCase.string("email")
            let name = AccountName.of(title: title, userName: try testCase.string("userName"))
            let account = AccountSummary(userName: name, email: email)
            let what = "\(title) <\(email)>"
            XCTAssertEqual(try testCase.string("name"), name, what)
            XCTAssertEqual(try testCase.optionalString("shownName"), account.shownName, what)
            XCTAssertEqual(try testCase.string("initial"), account.initial, what)
            XCTAssertEqual(try testCase.string("hiddenEmail"), account.hiddenEmail, what)
            XCTAssertEqual(try testCase.optionalString("clean"), AccountName.clean(title), what)
        }
    }

    func testHalfOfTheEmailsNameIsHidden() {
        XCTAssertEqual("asad*@asd.asd", AccountName.hiddenEmail("asadovych@asd.asd"))
        XCTAssertEqual("*@b.c", AccountName.hiddenEmail("a@b.c"))
    }
}
