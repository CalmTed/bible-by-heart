/// Unguessable one-sign-in values (Google's PKCE verifier and state, Apple's nonce) from the
/// system's secure random source, in base64url without padding, as both providers take them.
public enum RandomToken {
    /// `bytes` random bytes; 32 give 43 characters.
    public static func make(bytes: Int = 32) -> String {
        var random = SystemRandomNumberGenerator()
        return base64Url((0..<bytes).map { _ in UInt8.random(in: .min ... .max, using: &random) })
    }

    /// `bytes` in base64url (RFC 4648 section 5) without padding.
    public static func base64Url(_ bytes: [UInt8]) -> String {
        var text = ""
        var index = 0
        while index < bytes.count {
            let chunk = Array(bytes[index..<min(index + 3, bytes.count)])
            let value = chunk.enumerated().reduce(UInt32(0)) { sum, part in sum | UInt32(part.element) << UInt32(16 - 8 * part.offset) }
            for position in 0...chunk.count { text.append(alphabet[Int(value >> UInt32(18 - 6 * position)) & 0x3f]) }
            index += 3
        }
        return text
    }

    private static let alphabet = Array("ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_")
}
