/// The nonce of one Sign in with Apple: Apple's request carries `hashed`, so its token carries it
/// too, and the server is sent `raw`, which it hashes the same way to tie the token to this sign-in.
public struct AppleNonce: Equatable, Sendable {
    public let raw: String

    public init(raw: String = RandomToken.make()) { self.raw = raw }

    /// The lowercase hex SHA-256 of `raw`.
    public var hashed: String { Sha256.hex(raw) }
}
