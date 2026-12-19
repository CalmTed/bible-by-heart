import Core
import Foundation
import XCTest

final class GoogleWebSignInTest: XCTestCase {
    // The verifier of RFC 7636's own example, whose challenge it gives.
    private let signIn = GoogleWebSignIn(
        clientId: "123-abc.apps.googleusercontent.com", verifier: "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk", state: "s-1")

    private func query(_ url: URL?) -> [String: String] {
        let items = url.flatMap { URLComponents(url: $0, resolvingAgainstBaseURL: false)?.queryItems } ?? []
        return Dictionary(uniqueKeysWithValues: items.map { ($0.name, $0.value ?? "") })
    }

    func testGoogleSendsThePersonBackToTheClientIdTurnedAround() {
        XCTAssertEqual("com.googleusercontent.apps.123-abc", signIn.callbackScheme)
        XCTAssertEqual("com.googleusercontent.apps.123-abc:/oauth2redirect", signIn.redirectUri)
    }

    func testThePageAsksForACodeOverTheVerifiersS256Challenge() {
        let asked = query(signIn.authorizationUrl)
        XCTAssertEqual("accounts.google.com", signIn.authorizationUrl?.host)
        XCTAssertEqual("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM", asked["code_challenge"])
        XCTAssertEqual("S256", asked["code_challenge_method"])
        XCTAssertEqual("code", asked["response_type"])
        XCTAssertEqual("openid email profile", asked["scope"])
        XCTAssertEqual("s-1", asked["state"])
        XCTAssertEqual(signIn.clientId, asked["client_id"])
        XCTAssertEqual(signIn.redirectUri, asked["redirect_uri"])
        XCTAssertNil(asked["code_verifier"])
    }

    func testOnlyAnAnswerToThisSignInIsRead() throws {
        let back = { (query: String) in URL(string: "com.googleusercontent.apps.123-abc:/oauth2redirect?\(query)") }
        XCTAssertEqual(.code("4/xyz"), signIn.read(try XCTUnwrap(back("state=s-1&code=4/xyz"))))
        XCTAssertEqual(.unreadable, signIn.read(try XCTUnwrap(back("state=other&code=4/xyz"))))
        XCTAssertEqual(.unreadable, signIn.read(try XCTUnwrap(back("code=4/xyz"))))
        XCTAssertEqual(.refused, signIn.read(try XCTUnwrap(back("state=s-1&error=access_denied"))))
        XCTAssertEqual(.unreadable, signIn.read(try XCTUnwrap(back("state=s-1"))))
    }

    func testTheCodeIsTradedWithTheVerifierAndNoSecret() throws {
        let request = try XCTUnwrap(signIn.tokenRequest("4/x y"))
        XCTAssertEqual("https://oauth2.googleapis.com/token", request.url.absoluteString)
        XCTAssertEqual("POST", request.method)
        XCTAssertEqual("application/x-www-form-urlencoded", request.headers["Content-Type"])
        XCTAssertEqual(
            "client_id=123-abc.apps.googleusercontent.com&code=4%2Fx%20y&code_verifier=dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"
                + "&grant_type=authorization_code&redirect_uri=com.googleusercontent.apps.123-abc%3A%2Foauth2redirect",
            request.body.map { String(decoding: $0, as: UTF8.self) })
    }

    func testTheIdTokenIsReadOnlyFromAGoodAnswer() {
        let answer = { (status: Int, body: String) in HttpAnswer.answered(status: status, body: Data(body.utf8)) }
        XCTAssertEqual("t-1", GoogleWebSignIn.idToken(answer(200, "{\"access_token\":\"a\",\"id_token\":\"t-1\"}")))
        XCTAssertNil(GoogleWebSignIn.idToken(answer(200, "{\"access_token\":\"a\"}")))
        XCTAssertNil(GoogleWebSignIn.idToken(answer(400, "{\"id_token\":\"t-1\"}")))
        XCTAssertNil(GoogleWebSignIn.idToken(answer(200, "not json")))
        XCTAssertNil(GoogleWebSignIn.idToken(.failed(reason: "offline")))
    }

    func testTheAppSignsInAsItsOwnClientAtGoogle() throws {
        let signIn = try XCTUnwrap(GoogleWebSignIn.fresh())
        XCTAssertEqual(
            "com.googleusercontent.apps.757662665848-fnj0hlalo6hmi51j13rp0s27q2j1a8lu:/oauth2redirect", signIn.redirectUri)
    }

    func testNoClientAtGoogleMeansNoGoogleSignIn() {
        XCTAssertNil(GoogleWebSignIn.fresh(clientId: ""))
        XCTAssertNotEqual(GoogleWebSignIn.fresh(clientId: "1.apps")?.verifier, GoogleWebSignIn.fresh(clientId: "1.apps")?.verifier)
    }
}
