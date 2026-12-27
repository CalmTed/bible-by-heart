/// Text the person types themselves, in no listed translation. While an address is picked it
/// stands where a translation would, under `id`; a passage keeps it with no translation at all.
/// Its book names follow the interface's language, and its chapters and verses the numbering of
/// the translation of that language: Турконяк's in Ukrainian, otherwise the KJV's.
public enum OwnText {
    /// Stands for own text where a translation id is picked; never stored.
    public static let id = "own"

    /// The translation id a passage of `translationId` is stored with: none for own text.
    public static func storedId(_ translationId: String) -> String? { translationId == id ? nil : translationId }

    /// The book names of `translationId`, own text's those of `interfaceLanguage`; nil for a translation not offered.
    public static func language(_ translationId: String, _ interfaceLanguage: BookNameLanguage) -> BookNameLanguage? {
        translationId == id ? interfaceLanguage : ShippedTranslations.of(translationId)?.language
    }

    /// The chapters and verses of `translationId`, own text's numbered as in `interfaceLanguage`'s translation.
    public static func numbering(_ translationId: String, _ interfaceLanguage: BookNameLanguage) -> Numbering {
        if translationId != id { return Numbering.of(translationId) }
        return Numbering.of(interfaceLanguage == .ukrainian ? ShippedTranslations.turkoniak : ShippedTranslations.kjv)
    }
}
