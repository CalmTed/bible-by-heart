/// A language book names are given in. `rawValue` is what is stored.
public enum BookNameLanguage: String, CaseIterable, Sendable {
    case english = "en"
    case ukrainian = "uk"
    case russian = "ru"

    public var code: String { rawValue }

    public static func of(_ code: String) -> BookNameLanguage? { BookNameLanguage(rawValue: code) }
}
