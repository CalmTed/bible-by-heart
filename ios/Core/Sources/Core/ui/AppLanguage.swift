/// The two interface languages. Their strings live in `en.lproj` (English, also the fallback)
/// and `uk.lproj`. There is no Russian interface: a Russian phone is better served by Ukrainian
/// than by English, so it opens in Ukrainian. `rawValue` is what is stored.
public enum AppLanguage: String, CaseIterable, Sendable {
    case english = "en"
    case ukrainian = "uk"

    public var code: String { rawValue }

    public static func of(_ code: String) -> AppLanguage? { AppLanguage(rawValue: code) }

    /// The language for a phone whose first language is `languageCode`; English when it names none.
    public static func forPhone(_ languageCode: String?) -> AppLanguage {
        switch languageCode?.lowercased() {
        case "uk", "ru": .ukrainian
        default: .english
        }
    }

    /// The interface language: the one `chosen` in settings, else the one for a phone whose first
    /// language is `phoneLanguage`.
    public static func current(chosen: AppLanguage?, phoneLanguage: String?) -> AppLanguage {
        chosen ?? forPhone(phoneLanguage)
    }
}
