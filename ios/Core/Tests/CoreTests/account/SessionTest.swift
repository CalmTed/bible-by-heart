import Core
import XCTest

final class SessionTest: XCTestCase {
    private func readBack(_ session: Session) throws -> Session {
        try Session.from(try Json.decode(try Json.encode(.object(session.toJson()))))
    }

    func testASessionReadsBackFromItsJson() throws {
        let session = Session(accessToken: "access-1", refreshToken: "refresh-1")

        XCTAssertEqual(session, try readBack(session))
    }

    func testASessionKeepsTheNameAndEmailAndSaysNothingOfTheTokenInItsSummary() throws {
        let session = Session(accessToken: "access-1", refreshToken: "refresh-1", userName: "Anna", email: "a@b.c")

        XCTAssertEqual(session, try readBack(session))
        XCTAssertEqual(AccountSummary(userName: "Anna", email: "a@b.c"), session.summary)
    }

    func testASessionWithoutANameOrEmailReadsWithThemEmpty() throws {
        let session = try Session.from(try Json.decode("{\"accessToken\":\"access-1\",\"refreshToken\":\"refresh-1\"}"))

        XCTAssertEqual(Session(accessToken: "access-1", refreshToken: "refresh-1"), session)
    }

    func testASessionWithAMissingTokenIsRefused() {
        XCTAssertThrowsError(try Session.from(try Json.decode("{\"accessToken\":\"access-1\"}")))
    }

    func testASessionIsNotPrintedWithItsTokens() {
        let text = "\(Session(accessToken: "access-1", refreshToken: "refresh-1"))"

        XCTAssertFalse(text.contains("access-1"))
        XCTAssertFalse(text.contains("refresh-1"))
    }

    func testTheAccountIsNamedByItsNameElseItsEmail() {
        XCTAssertEqual("Anna", AccountSummary(userName: "Anna", email: "a@b.c").shownName)
        XCTAssertEqual("*@b.c", AccountSummary(userName: "", email: "a@b.c").shownName)
        XCTAssertNil(AccountSummary(userName: "", email: "").shownName)
    }
}
