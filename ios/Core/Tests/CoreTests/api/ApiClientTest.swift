import Core
import Foundation
import XCTest

final class ApiClientTest: XCTestCase {
    private let server = FakeServer()
    private let clock = TestClock()
    private lazy var client = testClient(server, clock: clock)

    func testACompatibleServerIsCalledAndItsAnswerReturned() {
        server.speaks()
        server[.healthcheck] = ServerAnswer(200, "OK")

        XCTAssertEqual(.ok(body: "OK"), client.call(.get, .healthcheck))
        XCTAssertEqual(1, server.calls(.healthcheck))
    }

    func testAnIncompatibleServerIsNotCalled() {
        server.speaks("9.9.9")

        XCTAssertEqual(.incompatible(serverVersion: "9.9.9"), client.call(.get, .healthcheck))
        XCTAssertEqual(0, server.calls(.healthcheck))
    }

    func testTheVersionIsAskedOnceAMinute() {
        server.speaks()
        server[.healthcheck] = ServerAnswer(200)

        _ = client.call(.get, .healthcheck)
        clock.now += ApiClient.versionCheckIntervalMs - 1
        _ = client.call(.get, .healthcheck)
        XCTAssertEqual(1, server.calls(.apiVersion))

        clock.now += 1
        _ = client.call(.get, .healthcheck)
        XCTAssertEqual(2, server.calls(.apiVersion))
    }

    func testAServerUpdatedToAnIncompatibleVersionIsNoticedAtTheNextCheck() {
        server.speaks()
        server[.healthcheck] = ServerAnswer(200)
        _ = client.call(.get, .healthcheck)

        server.speaks("9.9.9")
        clock.now += ApiClient.versionCheckIntervalMs

        XCTAssertEqual(.incompatible(serverVersion: "9.9.9"), client.call(.get, .healthcheck))
    }

    func testAVersionAnswerThatIsNotTheApisIsNoAnswerAndIsNotRemembered() {
        server[.apiVersion] = ServerAnswer(200, "<html>Sign in to the Wi-Fi</html>")

        guard case .noAnswer = client.call(.get, .healthcheck) else { return XCTFail("not no answer") }
        XCTAssertEqual(0, server.calls(.healthcheck))
        server.speaks()
        server[.healthcheck] = ServerAnswer(200)
        XCTAssertEqual(.ok(body: ""), client.call(.get, .healthcheck))
    }

    func testBeingOfflineIsNoAnswer() {
        server[.apiVersion] = ServerAnswer(0, failure: "timed out")

        guard case .noAnswer = client.call(.get, .healthcheck) else { return XCTFail("not no answer") }
    }

    func testAStatusOutside2xxIsRefusedWithTheServersText() {
        server.speaks()
        server[.emailCodeLogin] = ServerAnswer(401, "Wrong or expired code")

        XCTAssertEqual(
            .refused(status: 401, message: "Wrong or expired code"),
            client.call(.post, .emailCodeLogin, body: .object(JsonObject()))
        )
    }

    func testAFailingVersionCallIsReturnedAsItIs() {
        server[.apiVersion] = ServerAnswer(502, "Bad gateway")

        XCTAssertEqual(.refused(status: 502, message: "Bad gateway"), client.call(.get, .healthcheck))
    }

    func testALongRefusalIsCut() {
        server.speaks()
        server[.healthcheck] = ServerAnswer(502, "<html>" + String(repeating: "x", count: 10_000))

        guard case .refused(_, let message) = client.call(.get, .healthcheck) else { return XCTFail("not refused") }
        XCTAssertEqual(500, message.count)
    }

    func testAnOversizedAnswerIsNoAnswer() {
        server.speaks()
        server[.healthcheck] = ServerAnswer(200, String(repeating: "x", count: 5 * 1024 * 1024))

        guard case .noAnswer = client.call(.get, .healthcheck) else { return XCTFail("not no answer") }
    }

    func testABodyIsSentAsUtf8JsonWithTheMethodAndHeaders() throws {
        server.speaks()
        server[.editUserData] = ServerAnswer(200, "User data updated")
        let body = JsonValue.object(JsonObject([("userTitle", .string("Федір"))]))

        _ = client.call(.post, .editUserData, body: body, accessToken: "token")

        let sent = try XCTUnwrap(server.sent.last)
        XCTAssertEqual("https://api.test/api/user/edit", sent.url.absoluteString)
        XCTAssertEqual("POST", sent.method)
        XCTAssertEqual("application/json; charset=utf-8", sent.headers["Content-Type"])
        XCTAssertEqual("application/json", sent.headers["Accept"])
        XCTAssertEqual(true, sent.headers["User-Agent"]?.hasPrefix("BibleByHeart/"))
        XCTAssertEqual(true, sent.headers["User-Agent"]?.hasSuffix(" (iOS)"))
        XCTAssertEqual("Bearer token", sent.headers["Authorization"])
        XCTAssertEqual(body, try Json.decode(String(decoding: try XCTUnwrap(sent.body), as: UTF8.self)))
    }

    func testAQueryIsAddedToThePathEncoded() throws {
        server.speaks()
        server[.translationPassage] = ServerAnswer(200, "{}")

        _ = client.call(.get, .translationPassage, query: [("translationId", "a b&c"), ("bookIndex", "42"), ("name", "Ів*")])

        XCTAssertEqual(
            "https://api.test/api/translation/getPassage?translationId=a+b%26c&bookIndex=42&name=%D0%86%D0%B2*",
            try XCTUnwrap(server.sent.last).url.absoluteString
        )
    }

    func testAPlainHttpHostIsRefused() {
        XCTAssertNil(ApiClient(host: "http://api.test/"))
        XCTAssertNil(ApiClient(host: "https://api.test"))
    }
}
