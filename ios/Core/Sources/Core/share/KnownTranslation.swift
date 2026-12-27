/// A translation a share can be read against: its `id`, the `name` it is known by and the
/// `language` its book names are in. Each shipped translation comes in this shape.
public struct KnownTranslation: Hashable, Sendable {
    public let id: String
    public let name: String
    public let language: BookNameLanguage

    public init(id: String, name: String, language: BookNameLanguage) {
        self.id = id
        self.name = name
        self.language = language
    }

    /// The shipped translations, the ones a share is read against.
    public static let shipped: [KnownTranslation] = ShippedTranslations.all.map {
        KnownTranslation(id: $0.id, name: $0.name, language: $0.language)
    }
}
