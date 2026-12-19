import Foundation

/// The name an account is shown by, which the person can change, and how much of its email shows.
public enum AccountName {
    /// The lengths the server takes, in UTF-16 units.
    public static let min = 3
    public static let max = 50

    /// How many letters of an email's name show at most.
    private static let emailShown = 4

    /// The longest domain shown whole, and how much of each end of a longer one stays.
    private static let domainShown = 24
    private static let domainStart = 11
    private static let domainEnd = 12

    /// `typed` as a name the server takes: without the spaces around it, on one line; nil when it
    /// is too short or too long.
    public static func clean(_ typed: String) -> String? {
        let name = typed.trimmingCharacters(in: .whitespacesAndNewlines)
        guard (min...max).contains(name.utf16.count) else { return nil }
        return name.unicodeScalars.contains { $0.properties.generalCategory == .control } ? nil : name
    }

    /// The name shown of an account: its `title`, which the person chose, else the `userName` the server made.
    public static func of(title: String, userName: String) -> String {
        let chosen = title.trimmingCharacters(in: .whitespacesAndNewlines)
        return chosen.isEmpty ? userName : chosen
    }

    /// `email` with half of its name hidden, as "asad*@example.com", so someone looking on does
    /// not learn it. At most four letters show and a long domain loses its middle. Empty stays empty.
    public static func hiddenEmail(_ email: String) -> String {
        if email.isEmpty { return "" }
        let at = email.lastIndex(of: "@")
        let name = email[..<(at ?? email.endIndex)]
        let shown = name.prefix(Swift.min(emailShown, name.count / 2))
        guard let at else { return shown + "*" }
        return shown + "*@" + shortDomain(email[email.index(after: at)...])
    }

    private static func shortDomain(_ domain: Substring) -> String {
        domain.count <= domainShown ? String(domain) : domain.prefix(domainStart) + "…" + domain.suffix(domainEnd)
    }
}
