import Foundation

@testable import Core

/// Moments in Kyiv and the history entries of tests finished at them, for the reminder tests.
enum ReminderTestHistory {
    static let kyiv = TimeZone(identifier: "Europe/Kyiv") ?? .current

    /// "yyyy-MM-ddTHH:mm" in Kyiv, in epoch milliseconds.
    static func at(_ text: String) -> Int64 {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.timeZone = kyiv
        formatter.dateFormat = "yyyy-MM-dd'T'HH:mm"
        return Int64((formatter.date(from: text)?.timeIntervalSince1970 ?? 0) * 1000)
    }

    static func trainedAt(_ finished: Int64) -> HistoryEntry {
        HistoryEntry(
            id: "h\(finished)", createdAt: finished, sessionId: "s", passageId: "p", level: .l10,
            tries: [TestTry(startedAt: finished - 1000, finishedAt: finished)], question: TestQuestion(), errorCount: 0)
    }

    static func trainedAt(_ text: String) -> HistoryEntry { trainedAt(at(text)) }

    static func trained(_ history: [HistoryEntry]) -> TrainedDays {
        TrainedDays.of(HistoryDays.of(history, zone: kyiv), kyiv)
    }
}
