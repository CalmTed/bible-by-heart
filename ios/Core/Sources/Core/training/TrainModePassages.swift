/// Which passages a train mode takes into a session, and how many.
public enum TrainModePassages {
    /// A session never takes more passages than this when its mode sets no length.
    public static let most = 100

    /// The stored passages a mode's session draws from: every one but the archived, as the
    /// session itself leaves those out, so the counts shown match what a session takes. Disk
    /// work: run it through `Storage`.
    public static func unarchived(_ parts: Storage.Parts) throws -> [Passage] {
        unarchived(try parts.passages.all(), try parts.tags.all())
    }

    /// `passages` but those carrying an archive tag among `tags`; pure, so it is tested without
    /// a database.
    public static func unarchived(_ passages: [Passage], _ tags: [Tag]) -> [Passage] {
        let archiveTagIds = PassageJoin.archiveTagIds(tags)
        return passages.filter { passage in !passage.tagIds.contains { archiveTagIds.contains($0) } }
    }

    /// Whether `mode` takes `passage`: in the mode's translation (any, when it names none), with
    /// every tag it includes and none it leaves out, and, when it tests at a set level, earned up
    /// to that level, as `OpenLevels` says.
    public static func takes(_ mode: TrainMode, _ passage: Passage, developerMode: Bool) -> Bool {
        (mode.translationId == nil || passage.translationId == mode.translationId)
            && mode.includeTagIds.allSatisfy { passage.tagIds.contains($0) }
            && !mode.excludeTagIds.contains { passage.tagIds.contains($0) }
            && (mode.testAsLevel.map { OpenLevels.highest(passage.maxLevel, developerMode: developerMode) >= $0 } ?? true)
    }

    /// How many of `passages` a session of `mode` takes: those it `takes`, at most its session
    /// length, or at most `most` and never more than there are passages when it sets none.
    /// A disabled mode takes none.
    public static func count(_ mode: TrainMode, _ passages: [Passage], developerMode: Bool) -> Int {
        guard mode.enabled else { return 0 }
        let taken = passages.filter { takes(mode, $0, developerMode: developerMode) }.count
        return min(taken, mode.sessionLength ?? min(passages.count, most))
    }

    /// The passages of `passages` a session of `mode` trains, as many as it `count`s, in an order
    /// left to chance: the first ones in the mode's order. Oldest trained takes them as the daily
    /// session does (`DailyMix.order`), by their `turns`.
    public static func pick(
        _ mode: TrainMode,
        _ passages: [Passage],
        developerMode: Bool,
        random: SeededRandom,
        turns: [String: Turn] = [:]
    ) -> [Passage] {
        let taken = passages.filter { takes(mode, $0, developerMode: developerMode) }
        let taking = count(mode, passages, developerMode: developerMode)
        let ordered: [Passage]
        switch mode.order {
        case .address: ordered = PassageList.stable(taken) { $0.address < $1.address }
        case .recentlyCreated: ordered = PassageList.stable(taken) { $0.createdAt > $1.createdAt }
        case .level: ordered = PassageList.stable(taken) { $0.level > $1.level }
        case .maxLevel: ordered = PassageList.stable(taken) { $0.maxLevel > $1.maxLevel }
        case .oldestTrained: ordered = DailyMix.order(taken, taking, turns)
        }
        return Array(ordered.prefix(taking)).shuffled(by: random)
    }
}
