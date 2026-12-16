import Foundation

/// A passage worth repeating soon: its `id`, its `address` as shown and the `slippedWords` of its
/// last session. `last` is when that session's tests were taken.
public struct RepeatPassage: Hashable, Sendable {
    public let id: String
    public let address: String
    public let slippedWords: [String]
    public let last: Int64

    public init(id: String, address: String, slippedWords: [String], last: Int64) {
        self.id = id
        self.address = address
        self.slippedWords = slippedWords
        self.last = last
    }
}

/// The passages worth repeating soon, for the stats screen.
public enum StatsRepeat {
    /// The most passages listed, and so the most the repeat button trains at once.
    public static let shown = 10

    /// The weakest passages not deleted in which any test of their last session slipped: the
    /// largest share of their words slipped first, the latest first among equal shares, at most
    /// `shown`. `latest` holds each passage's tests of its last session, by passage id (see
    /// `HistoryStore.latestSessions`). `textOf` gives a passage's text for the words that slipped,
    /// `nameOf` its address as shown.
    public static func of(
        _ latest: [String: [HistoryEntry]],
        _ passages: [Passage],
        textOf: (Passage) -> String,
        nameOf: (Passage) -> String
    ) -> [RepeatPassage] {
        var weak: [(passage: RepeatPassage, share: Double, order: Int)] = []
        for passage in passages where !passage.deleted {
            let session = latest[passage.id] ?? []
            guard let newest = session.max(by: { $0.createdAt < $1.createdAt }), session.contains(where: { $0.errorCount > 0 }) else {
                continue
            }
            let words = PassageText.words(textOf(passage))
            weak.append(
                (
                    RepeatPassage(
                        id: passage.id, address: nameOf(passage),
                        slippedWords: FinishSummary.slippedWords(session, words), last: newest.createdAt
                    ),
                    Double(FinishSummary.slippedIndexes(session).count) / Double(max(1, words.count)),
                    weak.count
                ))
        }
        // Stable, as Kotlin's sortedWith: equal shares and moments keep the passages' order.
        return weak.sorted { a, b in
            if a.share != b.share { return a.share > b.share }
            if a.passage.last != b.passage.last { return a.passage.last > b.passage.last }
            return a.order < b.order
        }
        .prefix(shown)
        .map(\.passage)
    }
}
