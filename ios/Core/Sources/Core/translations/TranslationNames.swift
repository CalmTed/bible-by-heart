/// How a translation id reads where a person sees it. A shipped translation is named and its text
/// is fetched; own text is typed and its name is a string of its own.
public enum TranslationNames {
    /// The name of `id`; nil for own text and for an id not shipped.
    public static func of(_ id: String) -> String? { ShippedTranslations.of(id)?.name }

    /// The language the book names of a passage in `id` are in, on every screen: a shipped
    /// translation's; own text's (`OwnText.id` in the editor, no translation once saved), and an
    /// unknown id's, those of `interfaceLanguage`.
    public static func language(_ id: String?, _ interfaceLanguage: BookNameLanguage) -> BookNameLanguage {
        id.flatMap { OwnText.language($0, interfaceLanguage) } ?? interfaceLanguage
    }

    /// `address` of a passage in `id` as every screen writes it, in the language `language` gives.
    public static func title(_ address: Address, _ id: String?, _ interfaceLanguage: BookNameLanguage) -> String {
        address.format(language(id, interfaceLanguage))
    }

    /// Whether the text of `id` is typed by the person rather than fetched: own text.
    public static func typed(_ id: String) -> Bool { id == OwnText.id }
}
