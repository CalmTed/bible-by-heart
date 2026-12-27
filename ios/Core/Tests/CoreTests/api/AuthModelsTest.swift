import Core
import XCTest

final class AuthModelsTest: XCTestCase {
    func testAnEditRequestSendsOnlyTheGivenFieldsInTheServersNames() throws {
        let request = EditUserRequest(uuid: "u1", appLanguage: .ukrainian, birthDate: 946_684_800_000, isProfilePublic: .referenceLinkOnly)

        XCTAssertEqual(
            "{\"uuid\":\"u1\",\"appLanguage\":\"ua\",\"birthDate\":946684800000,\"isProfilePublic\":\"reference_link_olny\"}",
            try Json.encode(request.toJson())
        )
    }

    func testTheEmailCodeRequestsUseTheServersNames() throws {
        XCTAssertEqual(
            "{\"email\":\"a@b.c\",\"appLanguage\":\"ua\"}",
            try Json.encode(RequestEmailCodeRequest(email: "a@b.c", appLanguage: .ukrainian).toJson())
        )
        XCTAssertEqual(
            "{\"email\":\"a@b.c\",\"code\":\"012345\"}",
            try Json.encode(EmailCodeLoginRequest(email: "a@b.c", code: "012345").toJson())
        )
        XCTAssertEqual(
            "{\"accessToken\":\"a\",\"refreshToken\":\"r\"}",
            try Json.encode(RefreshTokenRequest(accessToken: "a", refreshToken: "r").toJson())
        )
    }

    func testAnswersAreReadFromTheServersJson() throws {
        XCTAssertEqual(
            LoginResponse(token: "a", refreshToken: "r"),
            try LoginResponse.from(try Json.decode("{\"token\":\"a\",\"refreshToken\":\"r\"}"))
        )
        XCTAssertEqual(
            RefreshTokenResponse(newAccessToken: "a2", refreshToken: "r2"),
            try RefreshTokenResponse.from(try Json.decode("{\"newAccessToken\":\"a2\",\"refreshToken\":\"r2\"}"))
        )
    }

    func testAnAnswerMissingAFieldIsRefused() throws {
        let json = try Json.decode("{\"token\":\"a\"}")
        XCTAssertThrowsError(try LoginResponse.from(json)) { XCTAssertTrue($0 is ApiFormatException) }
    }

    func testAnAnswerThatIsNotAnObjectIsRefused() throws {
        let json = try Json.decode("[\"a\",\"r\"]")
        XCTAssertThrowsError(try LoginResponse.from(json)) { XCTAssertTrue($0 is ApiFormatException) }
    }

    func testAProviderSignInSendsAppleItsNonceAndCodeAndGoogleNeither() throws {
        XCTAssertEqual(
            "{\"provider\":\"google\",\"idToken\":\"t\",\"appLanguage\":\"en\"}",
            try Json.encode(OauthLoginRequest(provider: .google, idToken: "t", appLanguage: .english).toJson()))
        XCTAssertEqual(
            "{\"provider\":\"apple\",\"idToken\":\"t\",\"nonce\":\"n\",\"authorizationCode\":\"c\"}",
            try Json.encode(OauthLoginRequest(provider: .apple, idToken: "t", nonce: "n", authorizationCode: "c").toJson()))
    }

    func testSecretsStayOutOfTheTextForm() {
        let texts = [
            "\(LoginResponse(token: "secret", refreshToken: "secret"))",
            "\(RequestEmailCodeRequest(email: "secret"))",
            "\(OauthLoginRequest(provider: .apple, idToken: "secret", nonce: "secret", authorizationCode: "secret"))",
            "\(EmailCodeLoginRequest(email: "secret", code: "secret"))",
            "\(RefreshTokenRequest(accessToken: "secret", refreshToken: "secret"))",
            "\(RefreshTokenResponse(newAccessToken: "secret", refreshToken: "secret"))",
        ]
        for text in texts { XCTAssertFalse(text.contains("secret"), text) }
    }
}
