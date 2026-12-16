/// The topic a suggested passage belongs to, so a picker can group passages and lean towards the
/// topics a person keeps choosing. Topics name a situation or a goal someone brings to scripture
/// (suffering, purity, who I am in Christ), never a bare subject. `rawValue` is how the bundled
/// dataset names it; `titleKey` is its name's key in the interface strings.
public enum SuggestionTheme: String, CaseIterable, Sendable {
    case sharing
    case forgiveness
    case identity
    case fear
    case suffering
    case purity
    case devotion
    case prayer
    case praise
    case word
    case others
    case wisdom
    case work
    case feasts
    case heaven

    public var code: String { rawValue }

    public var titleKey: String { "suggestion_theme_\(rawValue)" }

    public static func of(_ code: String) -> SuggestionTheme? { SuggestionTheme(rawValue: code) }

    /// The interface language topic names are written in for books named in `language`: English
    /// for English books, otherwise Ukrainian, since there is no Russian interface.
    public static func nameLanguage(_ language: BookNameLanguage) -> AppLanguage {
        language == .english ? .english : .ukrainian
    }
}
