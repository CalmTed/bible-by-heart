/// What the train mode editor stores, and the rules its choices follow.
public enum TrainModeEdit {
    /// The longest name a mode keeps.
    public static let nameMax = 20

    private static let minLength = 5
    private static let maxLength = 19

    /// The session lengths offered: nil for every passage, else a number of tests.
    public static let lengths: [Int?] = [nil] + (minLength...maxLength).map { $0 }

    /// The levels a mode can test at: nil for each passage's own level, else one level for all.
    public static let levels: [PassageLevel?] = [nil] + PassageLevel.allCases.map { $0 }

    /// A mode that ships with the app can be changed but not deleted.
    public static func canDelete(_ mode: TrainMode) -> Bool { !mode.builtIn }

    /// Includes the tag `tagId` in `mode`, or leaves it out again when it is included already. A
    /// tag is never included and left out at once, so including it takes it off the left-out list.
    public static func toggleInclude(_ mode: TrainMode, _ tagId: String) -> TrainMode {
        var next = mode
        if mode.includeTagIds.contains(tagId) {
            next.includeTagIds = mode.includeTagIds.filter { $0 != tagId }
        } else {
            next.includeTagIds = mode.includeTagIds + [tagId]
            next.excludeTagIds = mode.excludeTagIds.filter { $0 != tagId }
        }
        return next
    }

    /// Leaves the tag `tagId` out of `mode`, or takes it back off the left-out list; a tag is never
    /// both included and left out.
    public static func toggleExclude(_ mode: TrainMode, _ tagId: String) -> TrainMode {
        var next = mode
        if mode.excludeTagIds.contains(tagId) {
            next.excludeTagIds = mode.excludeTagIds.filter { $0 != tagId }
        } else {
            next.excludeTagIds = mode.excludeTagIds + [tagId]
            next.includeTagIds = mode.includeTagIds.filter { $0 != tagId }
        }
        return next
    }

    /// The tags the editor offers for `mode`: the `live` ones (`LiveTags`) and those `mode` already
    /// includes or leaves out among `tags`, so a tag no passage carries any longer can still be
    /// taken off it. Never the archive. Pure, so it is tested without a database.
    public static func offered(_ mode: TrainMode, _ tags: [Tag], live: [Tag]) -> [Tag] {
        let liveIds = Set(live.map(\.id))
        return tags.filter {
            !$0.deleted && $0.name != Tag.archivedName
                && (liveIds.contains($0.id) || mode.includeTagIds.contains($0.id) || mode.excludeTagIds.contains($0.id))
        }
    }

    /// The mode `id` as stored, with the tags a person can pick from, the built-in one named
    /// `selectedName`; nil when there is none. Disk work: run it through `Storage`.
    public static func load(_ parts: Storage.Parts, _ id: String, selectedName: String) throws -> Loaded? {
        guard let mode = try parts.trainModes.get(id) else { return nil }
        let tags = TagNames.shown(try parts.tags.all(), selectedName: selectedName)
        return Loaded(mode: mode, tags: offered(mode, tags, live: try LiveTags.of(parts, selectedName: selectedName)))
    }

    /// Stores what the editor changed since it `opened` the mode, as `edited`, on the mode as it is
    /// stored now (`onto`); a mode deleted meanwhile stays deleted. Disk work: run it through `Storage`.
    @discardableResult
    public static func save(_ parts: Storage.Parts, opened: TrainMode, edited: TrainMode) throws -> TrainMode? {
        try parts.inTransaction {
            guard let stored = try parts.trainModes.get(edited.id) else { return nil }
            return try parts.trainModes.save(onto(opened: opened, edited: edited, stored: stored))
        }
    }

    /// `stored` with what the editor changed since it `opened` the mode, as `edited` (see `Edited`). A
    /// tag is never included and left out at once: the list the editor changed keeps it.
    public static func onto(opened: TrainMode, edited: TrainMode, stored: TrainMode) -> TrainMode {
        let include = Edited.ids(opened.includeTagIds, edited.includeTagIds, stored.includeTagIds)
        let exclude = Edited.ids(opened.excludeTagIds, edited.excludeTagIds, stored.excludeTagIds)
        let includeChanged = edited.includeTagIds != opened.includeTagIds
        var mode = stored
        mode.name = Edited.value(opened.name, edited.name, stored.name)
        mode.enabled = Edited.value(opened.enabled, edited.enabled, stored.enabled)
        mode.sessionLength = Edited.value(opened.sessionLength, edited.sessionLength, stored.sessionLength)
        mode.translationId = Edited.value(opened.translationId, edited.translationId, stored.translationId)
        mode.includeTagIds = includeChanged ? include : include.filter { !exclude.contains($0) }
        mode.excludeTagIds = includeChanged ? exclude.filter { !include.contains($0) } : exclude
        mode.testAsLevel = Edited.value(opened.testAsLevel, edited.testAsLevel, stored.testAsLevel)
        mode.order = Edited.value(opened.order, edited.order, stored.order)
        return mode
    }

    /// Deletes `mode` unless it ships with the app; returns whether it was deleted. Disk work: run
    /// it through `Storage`.
    public static func delete(_ parts: Storage.Parts, _ mode: TrainMode) throws -> Bool {
        guard canDelete(mode) else { return false }
        return try parts.trainModes.delete(mode.id)
    }

    /// A stored mode and the tags the editor offers for it.
    public struct Loaded: Hashable, Sendable {
        public let mode: TrainMode
        public let tags: [Tag]
    }
}
