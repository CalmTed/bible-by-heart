import Foundation

#if canImport(FoundationNetworking)
    import FoundationNetworking
#endif

/// One sign-in with Google through the system's web sheet, with PKCE (RFC 7636), so no Google
/// library and no client secret: the sheet opens `authorizationUrl`, Google sends the person back
/// to `redirectUri` with a code, and `tokenRequest` trades the code for an ID token, which only the
/// `verifier` made here can do. `state` ties the answer to this sign-in.
public struct GoogleWebSignIn: Equatable, Sendable {
    /// The iPhone app's OAuth client at Google, public; bbh-api accepts its tokens by this id.
    public static let iphoneClientId = "757662665848-fnj0hlalo6hmi51j13rp0s27q2j1a8lu.apps.googleusercontent.com"

    public let clientId: String
    public let verifier: String
    public let state: String

    public init(clientId: String, verifier: String, state: String) {
        self.clientId = clientId
        self.verifier = verifier
        self.state = state
    }

    /// A sign-in with fresh secrets, or nil when the app has no client at Google.
    public static func fresh(clientId: String = iphoneClientId) -> GoogleWebSignIn? {
        guard !clientId.isEmpty else { return nil }
        return GoogleWebSignIn(clientId: clientId, verifier: RandomToken.make(), state: RandomToken.make(bytes: 16))
    }

    /// The scheme Google sends the person back with: the client id turned around, as Google
    /// registers it for an iPhone client.
    public var callbackScheme: String {
        clientId.split(separator: ".").reversed().joined(separator: ".")
    }

    public var redirectUri: String { "\(callbackScheme):/oauth2redirect" }

    /// The page the sheet opens.
    public var authorizationUrl: URL? {
        var parts = URLComponents(string: "https://accounts.google.com/o/oauth2/v2/auth")
        parts?.queryItems = [
            URLQueryItem(name: "client_id", value: clientId),
            URLQueryItem(name: "redirect_uri", value: redirectUri),
            URLQueryItem(name: "response_type", value: "code"),
            URLQueryItem(name: "scope", value: "openid email profile"),
            URLQueryItem(name: "code_challenge", value: RandomToken.base64Url(Sha256.digest(Array(verifier.utf8)))),
            URLQueryItem(name: "code_challenge_method", value: "S256"),
            URLQueryItem(name: "state", value: state),
            URLQueryItem(name: "prompt", value: "select_account"),
        ]
        return parts?.url
    }

    /// What Google's answer at the redirect says.
    public enum Answer: Equatable, Sendable {
        case code(String)

        /// The person said no on Google's page.
        case refused

        /// Not an answer to this sign-in.
        case unreadable
    }

    public func read(_ callback: URL) -> Answer {
        let items = URLComponents(url: callback, resolvingAgainstBaseURL: false)?.queryItems ?? []
        let value: (String) -> String? = { name in items.first { $0.name == name }?.value }
        guard value("state") == state else { return .unreadable }
        if value("error") == "access_denied" { return .refused }
        guard let code = value("code"), !code.isEmpty else { return .unreadable }
        return .code(code)
    }

    /// The call that trades `code` for the ID token.
    public func tokenRequest(_ code: String) -> HttpRequest? {
        guard let url = URL(string: "https://oauth2.googleapis.com/token") else { return nil }
        let fields = [
            ("client_id", clientId),
            ("code", code),
            ("code_verifier", verifier),
            ("grant_type", "authorization_code"),
            ("redirect_uri", redirectUri),
        ]
        let body = fields.map { "\(Self.formEncoded($0.0))=\(Self.formEncoded($0.1))" }.joined(separator: "&")
        return HttpRequest(
            url: url, method: "POST", headers: ["Content-Type": "application/x-www-form-urlencoded"], body: Data(body.utf8))
    }

    /// The ID token in Google's answer to `tokenRequest`, or nil when there is none.
    public static func idToken(_ answer: HttpAnswer) -> String? {
        guard case .answered(200, let body) = answer,
            case .object(let members)? = try? Json.decode(String(decoding: body, as: UTF8.self)),
            case .string(let token)? = members["id_token"], !token.isEmpty
        else { return nil }
        return token
    }

    private static let unreserved = CharacterSet(charactersIn: "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~")

    private static func formEncoded(_ text: String) -> String {
        text.addingPercentEncoding(withAllowedCharacters: unreserved) ?? ""
    }
}
