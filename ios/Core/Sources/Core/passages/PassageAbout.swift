import Foundation

/// What the passage editor tells about a saved passage: when it was `addedAt`, the day it was last
/// trained on, `lastTrainedDay` (nil for never), in how many `sessions` it was trained and for how
/// long in all (`timeMs`), the day each level was first reached, lowest first, the words that slip most by their
/// index (`slipping`) and the address it is often mixed up with. The errors guide only: no count
/// of them is here.
public struct PassageAbout: Hashable, Sendable {
    public struct LevelReached: Hashable, Sendable {
        public let level: PassageLevel
        public let day: LocalDate

        public init(_ level: PassageLevel, _ day: LocalDate) {
            self.level = level
            self.day = day
        }
    }

    public let addedAt: Int64
    public let lastTrainedDay: LocalDate?
    public let sessions: Int
    public let timeMs: Int64
    public let levelsReached: [LevelReached]
    public let slipping: Set<Int>
    public let oftenMixedUpWith: Address?

    /// `passage` as its history `history` tells, its days in `zone`; `passages` name the passages
    /// picked in its place, deleted ones too, and `sessionOf` gives every test of a session. A level
    /// earned by a test was reached on the day that test counts for.
    public static func of(
        _ passage: Passage,
        _ history: [HistoryEntry],
        _ passages: [Passage],
        zone: TimeZone,
        sessionOf: @escaping (String) throws -> [HistoryEntry]
    ) throws -> PassageAbout {
        let totals = PassageTotals.of(passage, history, passages)
        let own = history.filter { $0.passageId == passage.id }
        let testDays = TestDays(zone, sessionOf)
        let dayOf = { (at: Int64) throws -> LocalDate in
            try own.first { $0.createdAt == at }.map(testDays.of) ?? LocalDate.of(at, in: zone)
        }
        return try PassageAbout(
            addedAt: passage.createdAt,
            lastTrainedDay: own.max { $0.createdAt < $1.createdAt }.map(testDays.of),
            sessions: Set(own.map(\.sessionId)).count,
            timeMs: totals.timeMs,
            levelsReached: passage.levelReachedAt.sorted { $0.key < $1.key }.map { LevelReached($0.key, try dayOf($0.value)) },
            slipping: totals.slipping(),
            oftenMixedUpWith: totals.oftenMixedUpWith
        )
    }

    /// The saved passage `id` as `of` tells it, its days in `zone`; nil when it is not there. Disk work: run it
    /// through `Storage`.
    public static func load(_ parts: Storage.Parts, _ id: String, zone: TimeZone) throws -> PassageAbout? {
        guard let passage = try parts.passages.get(id) else { return nil }
        let history = try parts.history.ofPassage(id)
        let pickedIds = Set(history.flatMap(\.wrongPassageIds))
        let picked = pickedIds.isEmpty ? [] : try parts.passages.allWithDeleted().filter { pickedIds.contains($0.id) }
        return try of(passage, history, picked, zone: zone, sessionOf: parts.history.session)
    }
}
