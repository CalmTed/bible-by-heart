/// An address read out of text: the `address`, the `language` its book was named in, and the
/// `reference` exactly as it stood in the text ("Jn. 3:16"), so it can be cut out of a shared verse.
public struct ParsedAddress: Hashable, Sendable {
    public let address: Address
    public let language: BookNameLanguage
    public let reference: String

    public init(address: Address, language: BookNameLanguage, reference: String) {
        self.address = address
        self.language = language
        self.reference = reference
    }
}
