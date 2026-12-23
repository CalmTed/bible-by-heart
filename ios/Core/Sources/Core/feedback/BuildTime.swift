import Foundation

/// When a build was made, read from its number: the build time in UTC as yyMMddHH and the tens
/// digit of the minute, on both phones and in both stores.
public enum BuildTime {
    /// The time `buildNumber` says, in milliseconds, to ten minutes; nil for a number that is no such time.
    public static func of(_ buildNumber: String) -> Int64? {
        let digits = buildNumber.utf8.map { Int($0) - 48 }
        guard digits.count == 9, digits.allSatisfy({ (0...9).contains($0) }) else { return nil }
        let pair = { (at: Int) in digits[at] * 10 + digits[at + 1] }
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = TimeZone(secondsFromGMT: 0) ?? .current
        let parts = DateComponents(
            calendar: calendar, year: 2000 + pair(0), month: pair(2), day: pair(4), hour: pair(6), minute: digits[8] * 10)
        guard parts.isValidDate(in: calendar), let date = calendar.date(from: parts) else { return nil }
        return Int64(date.timeIntervalSince1970) * 1000
    }
}
