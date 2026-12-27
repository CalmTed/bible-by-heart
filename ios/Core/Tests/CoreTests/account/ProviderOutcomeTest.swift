import Core
import XCTest

final class ProviderOutcomeTest: XCTestCase {
    func testTheServersAnswerDecidesTheOutcome() {
        XCTAssertEqual(.signedIn, ProviderOutcome.of(.done(())))
        XCTAssertEqual(.refused, ProviderOutcome.of(.refused(status: 401, message: "Unable to login")))
        XCTAssertEqual(.limited, ProviderOutcome.of(.refused(status: 429, message: "Too many")))
        XCTAssertEqual(.noAnswer, ProviderOutcome.of(.unavailable(reason: "offline")))
    }

    func testAClosedSheetSaysNothingAndAFailureNamesItsProvider() {
        XCTAssertNil(ProviderOutcome.cancelled.notice(.apple))
        XCTAssertNil(ProviderOutcome.signedIn.notice(.google))
        XCTAssertEqual("google_failed", ProviderOutcome.noToken.notice(.google))
        XCTAssertEqual("apple_refused", ProviderOutcome.refused.notice(.apple))
        XCTAssertEqual("apple_not_on_phone", ProviderOutcome.notOnPhone.notice(.apple))
        XCTAssertEqual("sign_in_wait", ProviderOutcome.limited.notice(.apple))
    }
}
