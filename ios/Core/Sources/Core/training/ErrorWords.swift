/// A word the person got wrong in a passage: where it stands, what they gave, and how often.
public struct ErrorWord: Hashable, Sendable {
    public let index: Int
    public let given: String
    public let times: Int

    public init(index: Int, given: String, times: Int) {
        self.index = index
        self.given = given
        self.times = times
    }
}

/// The words a passage's history shows the person getting wrong, so tests can aim at them.
public enum ErrorWords {
    /// Each distinct wrong word of `passageId`, most often wrong first; ties keep history order.
    public static func of(_ history: [HistoryEntry], _ passageId: String) -> [ErrorWord] {
        var seen: [WrongWord] = []
        var times: [WrongWord: Int] = [:]
        for entry in history where entry.passageId == passageId {
            for word in entry.wrongWords {
                if times[word] == nil { seen.append(word) }
                times[word, default: 0] += 1
            }
        }
        let counted = seen.map { ErrorWord(index: $0.index, given: $0.given, times: times[$0] ?? 0) }
        return PassageList.stable(counted) { $0.times > $1.times }
    }
}
