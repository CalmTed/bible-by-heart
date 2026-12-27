/// The ids of tests moved from the old app, made from what they hold rather than at random: "old-",
/// when the test finished, "-" and its level, and "-n" for the n-th earlier test of the list that
/// shares both. So one old history moved on two phones gives the same ids, and its tests never
/// count twice once the phones sync. The database's migration gives tests moved before the same.
public enum OldTestIds {
    public static func of(_ history: [HistoryEntry]) -> [HistoryEntry] {
        var seen: [String: Int] = [:]
        return history.map { entry in
            let base = "old-\(entry.createdAt)-\(entry.level.code)"
            let earlier = seen[base, default: 0]
            seen[base] = earlier + 1
            return HistoryEntry(
                id: earlier == 0 ? base : "\(base)-\(earlier)",
                createdAt: entry.createdAt,
                sessionId: entry.sessionId,
                passageId: entry.passageId,
                level: entry.level,
                tries: entry.tries,
                question: entry.question,
                errorCount: entry.errorCount,
                errorKinds: entry.errorKinds,
                wrongAddresses: entry.wrongAddresses,
                wrongPassageIds: entry.wrongPassageIds,
                wrongWords: entry.wrongWords
            )
        }
    }
}
