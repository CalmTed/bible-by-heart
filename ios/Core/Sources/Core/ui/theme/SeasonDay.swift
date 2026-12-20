import Foundation

/// The day whose season home's picture and the app's colors follow: today, or the day set by hand
/// in the developer group to look at its season. Only the look follows it, never what is trained or
/// counted, and it is forgotten when the app's process ends.
@MainActor
public enum SeasonDay {
    /// The day set by hand; nil for today.
    public static var tried: LocalDate?

    public static func get() -> LocalDate { tried ?? LocalDate.of(Storage.systemClock(), in: .current) }

    /// The day `text` names as 2027-03-26; nil when it names none.
    public nonisolated static func parse(_ text: String) -> LocalDate? {
        guard text.utf8.count == 10, text.utf8.allSatisfy({ (48...57).contains($0) || $0 == 45 }) else { return nil }
        return LocalDate.parse(text)
    }
}
