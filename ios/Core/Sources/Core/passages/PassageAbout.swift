/// What the passage editor tells about a saved passage: when it was `addedAt` and
/// `lastTrainedAt` (nil for never), in how many `sessions` it was trained and for how long in all
/// (`timeMs`), when each level was first reached, lowest first, the words that slip most by their
/// index (`slipping`) and the address it is often mixed up with. The errors guide only: no count
/// of them is here.
public struct PassageAbout: Hashable, Sendable {
    public struct LevelReached: Hashable, Sendable {
        public let level: PassageLevel
        public let at: Int64

        public init(_ level: PassageLevel, _ at: Int64) {
            self.level = level
            self.at = at
        }
    }

    public let addedAt: Int64
    public let lastTrainedAt: Int64?
    public let sessions: Int
    public let timeMs: Int64
    public let levelsReached: [LevelReached]
    public let slipping: Set<Int>
    public let oftenMixedUpWith: Address?

    /// `passage` as its history `history` tells; `passages` name the passages picked in its
    /// place, deleted ones too.
    public static func of(_ passage: Passage, _ history: [HistoryEntry], _ passages: [Passage]) -> PassageAbout {
        let totals = PassageTotals.of(passage, history, passages)
        let own = history.filter { $0.passageId == passage.id }
        return PassageAbout(
            addedAt: passage.createdAt,
            lastTrainedAt: own.map(\.createdAt).max(),
            sessions: Set(own.map(\.sessionId)).count,
            timeMs: totals.timeMs,
            levelsReached: passage.levelReachedAt.sorted { $0.key < $1.key }.map { LevelReached($0.key, $0.value) },
            slipping: totals.slipping(),
            oftenMixedUpWith: totals.oftenMixedUpWith
        )
    }

    /// The saved passage `id` as `of` tells it; nil when it is not there. Disk work: run it
    /// through `Storage`.
    public static func load(_ parts: Storage.Parts, _ id: String) throws -> PassageAbout? {
        guard let passage = try parts.passages.get(id) else { return nil }
        let history = try parts.history.ofPassage(id)
        let pickedIds = Set(history.flatMap(\.wrongPassageIds))
        let picked = pickedIds.isEmpty ? [] : try parts.passages.allWithDeleted().filter { pickedIds.contains($0.id) }
        return of(passage, history, picked)
    }
}
