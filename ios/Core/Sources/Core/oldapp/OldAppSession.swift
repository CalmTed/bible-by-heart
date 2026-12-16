/// The sign-in the old app kept in the Keychain (expo-secure-store's `accessToken` and
/// `refreshToken`), moved into this app's own sealed session so an update keeps the person
/// signed in.
///
/// The old tokens carry no server: they are taken as production's, the server the App Store
/// build talked to, so only a build that talks to production moves them; another build leaves
/// them where they are. A session this app already keeps wins: the old one is not moved over it.
/// Once moved, the old tokens are forgotten, so a later sign-out stays signed out.
public enum OldAppSession {
    /// The old app's two tokens as it kept them.
    public struct Tokens: Equatable, Sendable, CustomStringConvertible {
        public let accessToken: String
        public let refreshToken: String

        public init(accessToken: String, refreshToken: String) {
            self.accessToken = accessToken
            self.refreshToken = refreshToken
        }

        public var description: String { "Tokens(accessToken=***, refreshToken=***)" }
    }

    /// Where the old app's tokens are: read on a worker, and forgotten once moved.
    public protocol Keychain: Sendable {
        /// Both tokens, or nil when either is missing or empty.
        func read() -> Tokens?
        func forget()
    }

    /// The session the old app's `tokens` make for a build talking to `server`; nil when there are
    /// none or they are not that server's.
    public static func session(_ tokens: Tokens?, server: ApiHost.Server) -> Session? {
        guard let tokens, server == .production, !tokens.accessToken.isEmpty, !tokens.refreshToken.isEmpty else { return nil }
        return Session(accessToken: tokens.accessToken, refreshToken: tokens.refreshToken)
    }

    /// Moves the old app's session from `keychain` into `store` when this app keeps none and the
    /// tokens are `server`'s; true when it moved. Disk work: run it through `Storage`.
    @discardableResult
    public static func move(from keychain: any Keychain, into store: SessionStore, server: ApiHost.Server) throws -> Bool {
        guard try store.load() == nil, let session = session(keychain.read(), server: server) else { return false }
        try store.save(session)
        keychain.forget()
        return true
    }
}
