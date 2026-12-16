/// A passage the app suggests learning. Translations number their verses differently (Psalm 23
/// is Psalm 22 in the Greek-based numbering), so the passage carries its address in each
/// numbering the dataset covers, and none where that translation does not have the passage.
public struct SuggestedPassage: Hashable, Sendable {
    /// The numbering of every translation with no table of its own: ESV, the KJV, a named one.
    public static let kjvNumbering = "kjv"

    public let id: String
    public let theme: SuggestionTheme
    /// By numbering: `kjvNumbering` or the id of a translation with a numbering of its own.
    public let addresses: [String: Address]

    public init(id: String, theme: SuggestionTheme, addresses: [String: Address]) {
        self.id = id
        self.theme = theme
        self.addresses = addresses
    }

    /// The passage's address in the translation `translationId`, or nil when that translation
    /// lacks the passage or numbers its verses in a way the dataset does not cover.
    public func addressIn(_ translationId: String) -> Address? {
        Numbering.of(translationId) === Numbering.kjv ? addresses[Self.kjvNumbering] : addresses[translationId]
    }
}
