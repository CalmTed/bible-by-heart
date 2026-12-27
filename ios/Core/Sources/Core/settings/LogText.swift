import Foundation

/// The device log as text: one line per entry, in the order given (newest first from the store),
/// for the log page and for the share sheet.
public enum LogText {
    /// One entry: its time in `zone`, its kind, its tag and its message.
    public static func line(_ entry: LogEntry, zone: TimeZone) -> String {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = zone
        let date = Date(timeIntervalSince1970: TimeInterval(entry.createdAt) / 1000)
        let p = calendar.dateComponents([.year, .month, .day, .hour, .minute, .second], from: date)
        let time = String(
            format: "%04d-%02d-%02d %02d:%02d:%02d",
            p.year ?? 0, p.month ?? 0, p.day ?? 0, p.hour ?? 0, p.minute ?? 0, p.second ?? 0)
        let kind = entry.kind == .error ? "ERROR" : "EVENT"
        return "\(time) \(kind) \(entry.tag): \(entry.message)"
    }

    /// The whole log under a first line naming the app's `version`.
    public static func export(_ version: String, _ entries: [LogEntry], zone: TimeZone) -> String {
        (["Bible by Heart \(version)"] + entries.map { line($0, zone: zone) }).joined(separator: "\n")
    }
}
