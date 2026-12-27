import Core
import Foundation
import XCTest

final class AccountClientTest: XCTestCase {
    private final class Saved: @unchecked Sendable {
        var sessions: [Session] = []
    }

    private let server = FakeServer()
    private let saved = Saved()
    private lazy var client = AccountClient(api: testClient(server)) { [saved] in saved.sessions.append($0) }

    override func setUp() {
        server.speaks()
    }

    private func sentTo(_ endpoint: ApiEndpoint) -> HttpRequest? {
        server.sent.last { $0.url.path == "/" + endpoint.path }
    }

    private func bodySentTo(_ endpoint: ApiEndpoint) -> String {
        sentTo(endpoint)?.body.map { String(decoding: $0, as: UTF8.self) } ?? ""
    }

    func testACodeRequestSendsTheEmailAndLanguageAndKeepsNothing() {
        server[.requestEmailCode] = ServerAnswer(200, "{\"sent\":true}")

        XCTAssertTrue(client.requestEmailCode("a@b.c", .ukrainian).isDone)
        XCTAssertEqual("{\"email\":\"a@b.c\",\"appLanguage\":\"ua\"}", bodySentTo(.requestEmailCode))
        XCTAssertEqual([], saved.sessions)
    }

    func testACodeRequestTooSoonIsRefusedWithItsStatus() {
        server[.requestEmailCode] = ServerAnswer(429, "A code was sent a moment ago")

        guard case .refused(let status, _) = client.requestEmailCode("a@b.c", nil) else { return XCTFail("not refused") }
        XCTAssertEqual(429, status)
    }

    func testUserInfoAsksWithTheAccessTokenAndReadsTheNameAndEmail() {
        server[.getUserData] = ServerAnswer(200, "{\"uuid\":\"u-1\",\"userName\":\"Anna\",\"email\":\"a@b.c\",\"passwordHash\":\"x\"}")

        XCTAssertEqual(
            .done(AccountInfo(id: "u-1", summary: AccountSummary(userName: "Anna", email: "a@b.c"))), client.userInfo("access-1"))
        XCTAssertEqual("Bearer access-1", sentTo(.getUserData)?.headers["Authorization"])
    }

    func testRemoveSendsADeleteWithTheAccessTokenAndNoUserId() {
        server[.removeUser] = ServerAnswer(200, "User was removed if existed")

        XCTAssertTrue(client.remove("access-1").isDone)
        XCTAssertEqual("DELETE", sentTo(.removeUser)?.method)
        XCTAssertEqual("Bearer access-1", sentTo(.removeUser)?.headers["Authorization"])
        XCTAssertEqual("{}", bodySentTo(.removeUser))
    }

    func testAnAppleSignInSendsTheTokenNonceAndCodeAndKeepsTheTokens() {
        server[.oauthLogin] = ServerAnswer(200, "{\"token\":\"access-1\",\"refreshToken\":\"refresh-1\"}")

        let request = OauthLoginRequest(provider: .apple, idToken: "id-1", appLanguage: .ukrainian, nonce: "n-1", authorizationCode: "c-1")
        XCTAssertTrue(client.logInWithProvider(request).isDone)
        XCTAssertEqual(
            "{\"provider\":\"apple\",\"idToken\":\"id-1\",\"nonce\":\"n-1\",\"authorizationCode\":\"c-1\",\"appLanguage\":\"ua\"}",
            bodySentTo(.oauthLogin))
        XCTAssertEqual([Session(accessToken: "access-1", refreshToken: "refresh-1")], saved.sessions)
    }

    func testASignInKeepsTheTokens() {
        server[.emailCodeLogin] = ServerAnswer(200, "{\"token\":\"access-1\",\"refreshToken\":\"refresh-1\"}")

        _ = client.logInWithEmailCode("a@b.c", "123456", .english)

        XCTAssertEqual([Session(accessToken: "access-1", refreshToken: "refresh-1")], saved.sessions)
        XCTAssertEqual("{\"email\":\"a@b.c\",\"code\":\"123456\",\"appLanguage\":\"en\"}", bodySentTo(.emailCodeLogin))
    }

    func testARefusedSignInKeepsNothingAndSaysWhy() {
        server[.emailCodeLogin] = ServerAnswer(401, "Wrong or expired code")

        guard case .refused(let status, let message) = client.logInWithEmailCode("a@b.c", "000000", nil) else {
            return XCTFail("not refused")
        }
        XCTAssertEqual(401, status)
        XCTAssertEqual("Wrong or expired code", message)
        XCTAssertEqual([], saved.sessions)
    }

    func testASignInWithoutAnAnswerIsUnavailableNotAFailure() {
        server[.emailCodeLogin] = ServerAnswer(200, failure: "offline")

        guard case .unavailable = client.logInWithEmailCode("a@b.c", "123456", nil) else { return XCTFail("not unavailable") }
        XCTAssertEqual([], saved.sessions)
    }

    func testAnAnswerThatIsNotTheContractIsUnavailable() {
        server[.emailCodeLogin] = ServerAnswer(200, "{\"token\":\"access-1\"}")

        guard case .unavailable = client.logInWithEmailCode("a@b.c", "123456", nil) else { return XCTFail("not unavailable") }
        XCTAssertEqual([], saved.sessions)
    }

    func testARefreshReplacesTheTokensWithTheNewPair() {
        server[.refreshToken] = ServerAnswer(200, "{\"newAccessToken\":\"access-2\",\"refreshToken\":\"refresh-2\"}")

        let result = client.refresh(Session(accessToken: "access-1", refreshToken: "refresh-1"))

        XCTAssertEqual(.done(Session(accessToken: "access-2", refreshToken: "refresh-2")), result)
        XCTAssertEqual([Session(accessToken: "access-2", refreshToken: "refresh-2")], saved.sessions)
        XCTAssertTrue(bodySentTo(.refreshToken).contains("\"accessToken\":\"access-1\""))
    }

    func testAFailedRefreshKeepsTheOldTokens() {
        server[.refreshToken] = ServerAnswer(401, "Expired")

        XCTAssertEqual(
            .refused(status: 401, message: "Expired"), client.refresh(Session(accessToken: "access-1", refreshToken: "refresh-1")))
        XCTAssertEqual([], saved.sessions)
    }
}
