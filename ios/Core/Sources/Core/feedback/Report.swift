import Foundation

/// What a person wrote with the report button, and the few facts that make it readable: the
/// screen they were on, the app's version and the phone system's. Nothing else: no account, no
/// device id. `email` is where a reply can go, only when the person turned that on in the form.
/// It stays on the phone until the API takes it.
///
/// `id` is made when the report is written and sent with every try, so a report that reaches the
/// API twice is kept there once.
public struct Report: Hashable, Sendable {
    /// The longest text the API takes, counted as Kotlin and JavaScript both count a string's
    /// length: in UTF-16 units.
    public static let textMax = 4000

    /// The longest email the API takes.
    public static let emailMax = 254

    /// A version the API cannot read is sent as this, so the report still goes.
    public static let unknownVersion = "unknown"

    private static let appVersionMax = 32
    private static let systemVersionMax = 16

    public let id: String
    public let createdAt: Int64
    public let text: String
    public let screen: String
    public let appVersion: String
    /// The phone system's version; stored in the `android_version` column both apps share.
    public let systemVersion: String
    public let email: String?

    public init(
        id: String,
        createdAt: Int64,
        text: String,
        screen: String,
        appVersion: String,
        systemVersion: String,
        email: String? = nil
    ) {
        self.id = id
        self.createdAt = createdAt
        self.text = text
        self.screen = screen
        self.appVersion = appVersion
        self.systemVersion = systemVersion
        self.email = email
    }

    /// Whether `email` is one the API takes for a reply, by the same pattern it checks: an email
    /// it refused would drop the whole report, so the form lets only these through. The pattern
    /// is `[A-Za-z0-9._%+'-]+@[A-Za-z0-9-]+(\.[A-Za-z0-9-]+)*\.[A-Za-z]{2,}`.
    public static func isEmail(_ email: String) -> Bool {
        guard email.utf16.count <= emailMax else { return false }
        let halves = email.split(separator: "@", omittingEmptySubsequences: false)
        guard halves.count == 2, !halves[0].isEmpty, halves[0].allSatisfy({ isAscii($0, letterDigitOr: "._%+'-") }) else {
            return false
        }
        let labels = halves[1].split(separator: ".", omittingEmptySubsequences: false)
        guard labels.count >= 2, let top = labels.last, top.count >= 2, top.allSatisfy({ isAscii($0, letterDigitOr: nil) && !$0.isNumber })
        else {
            return false
        }
        return labels.allSatisfy { !$0.isEmpty && $0.allSatisfy { isAscii($0, letterDigitOr: "-") } }
    }

    /// A new report of `text`, trimmed, written on `screen` at `now`. The text has to hold
    /// something and fit `textMax`, which the form checks before it calls this; `screen` is one
    /// of the app's own plain names. `email`, when given, is trimmed and has to be one the API
    /// takes (`isEmail`), which the form also checks. The versions come from the system, so they
    /// are only cut to the characters and length the API takes.
    public static func write(
        text: String,
        email: String?,
        screen: String,
        appVersion: String,
        systemVersion: String,
        now: Int64
    ) throws(InvalidValue) -> Report {
        let trimmed = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { throw InvalidValue("a report holds some text") }
        guard trimmed.utf16.count <= textMax else { throw InvalidValue("a report's text is at most \(textMax) characters") }
        guard (1...64).contains(screen.count), screen.allSatisfy({ isAscii($0, letterDigitOr: "_.-") }) else {
            throw InvalidValue("not a plain screen name: \(screen)")
        }
        let replyTo = email?.trimmingCharacters(in: .whitespacesAndNewlines)
        // The address itself stays out of the message, which may reach the log.
        if let replyTo, !isEmail(replyTo) { throw InvalidValue("not an email the API takes") }
        return Report(
            id: RecordId.random(),
            createdAt: now,
            text: trimmed,
            screen: screen,
            appVersion: version(appVersion, allowed: ".+-", max: appVersionMax),
            systemVersion: version(systemVersion, allowed: ".", max: systemVersionMax),
            email: replyTo
        )
    }

    private static func version(_ raw: String, allowed: String, max: Int) -> String {
        let kept = String(raw.filter { isAscii($0, letterDigitOr: allowed) }.prefix(max))
        return kept.isEmpty ? unknownVersion : kept
    }

    /// Whether `character` is an ASCII letter or digit, or one of `others`.
    private static func isAscii(_ character: Character, letterDigitOr others: String?) -> Bool {
        guard character.isASCII else { return false }
        return character.isLetter || character.isNumber || (others?.contains(character) ?? false)
    }
}
