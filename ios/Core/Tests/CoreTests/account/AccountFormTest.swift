import Core
import XCTest

final class AccountFormTest: XCTestCase {
    func testAnEmailIsTheOneTheApiAccepts() {
        XCTAssertNil(AccountForm.emailBreaks("someone@example.com"))
        XCTAssertEqual(.email, AccountForm.emailBreaks("someone@example"))
        XCTAssertEqual(.email, AccountForm.emailBreaks("someone"))
        XCTAssertEqual(.email, AccountForm.emailBreaks(""))
    }

    func testACodeIsSixDigitsWithSpacesOrDashesBetweenThem() {
        XCTAssertNil(AccountForm.codeBreaks("123456"))
        XCTAssertNil(AccountForm.codeBreaks("123 456"))
        XCTAssertNil(AccountForm.codeBreaks("123-456"))
        XCTAssertEqual(.code, AccountForm.codeBreaks("12345"))
        XCTAssertEqual(.code, AccountForm.codeBreaks("1234567"))
        XCTAssertEqual(.code, AccountForm.codeBreaks("12a456"))
        XCTAssertEqual(.code, AccountForm.codeBreaks("123456a"))
        XCTAssertEqual(.code, AccountForm.codeBreaks("١٢٣٤٥٦"))
    }

    func testTheCodeSentIsItsDigitsOnly() {
        XCTAssertEqual("123456", AccountForm.code("123 456"))
        XCTAssertEqual("123456", AccountForm.code("123-456"))
        XCTAssertEqual("", AccountForm.code("  "))
    }

    func testARefusedCodeRequestSaysWhetherToWaitOrThatTheEmailWasNotSent() {
        XCTAssertEqual(.wait, AccountForm.codeRequestRefusal(429))
        XCTAssertEqual(.notSent, AccountForm.codeRequestRefusal(502))
        XCTAssertEqual(.checkInput, AccountForm.codeRequestRefusal(400))
        XCTAssertEqual(.checkInput, AccountForm.codeRequestRefusal(500))
    }

    func testARefusedCodeSignInNamesTheWaitOnlyWhenTheServerLimitedTheTries() {
        XCTAssertEqual(.wrong, AccountForm.codeSignInRefusal(401))
        XCTAssertEqual(.wait, AccountForm.codeSignInRefusal(429))
        XCTAssertEqual(.checkInput, AccountForm.codeSignInRefusal(400))
        XCTAssertEqual(.checkInput, AccountForm.codeSignInRefusal(500))
    }
}
