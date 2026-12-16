import Core
import XCTest

final class DeveloperPasswordTest: XCTestCase {
    func testTheAnswerIsSeventeenTimesTheNumberModuloNineNineNineNine() {
        XCTAssertEqual(0, DeveloperPassword.answerFor(0))
        XCTAssertEqual(17, DeveloperPassword.answerFor(1))
        XCTAssertEqual(17, DeveloperPassword.answerFor(10000))
    }

    func testTheTypedAnswerIsAcceptedWithSpacesAroundIt() {
        XCTAssertTrue(DeveloperPassword.isAnswer(1, "17"))
        XCTAssertTrue(DeveloperPassword.isAnswer(1, " 17 "))
    }

    func testAnotherNumberOrAPaddedAnswerIsRefused() {
        XCTAssertFalse(DeveloperPassword.isAnswer(1, "18"))
        XCTAssertFalse(DeveloperPassword.isAnswer(1, "017"))
        XCTAssertFalse(DeveloperPassword.isAnswer(1, ""))
    }

    func testANewNumberStaysInItsRange() {
        var random = SystemRandomNumberGenerator()
        for _ in 0..<1000 {
            XCTAssertTrue((0...DeveloperPassword.largestNumber).contains(DeveloperPassword.newNumber(&random)))
        }
    }
}
