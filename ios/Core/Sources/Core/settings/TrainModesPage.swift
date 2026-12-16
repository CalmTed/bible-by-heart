/// What the train modes page shows: each stored mode with how many passages a session of it
/// takes, and the mode a session starts with, as the chosen one `activeId` when it is enabled.
public struct TrainModesPage: Hashable, Sendable {
    public let modes: [Line]
    public let activeId: String?

    /// One mode as the page lists it.
    public struct Line: Hashable, Sendable {
        public let id: String
        public let name: String
        public let enabled: Bool
        public let passages: Int
    }

    /// The most modes a person keeps.
    public static let maxModes = 5

    /// The id of the mode a session starts with: the chosen one when it is enabled, else the first
    /// enabled one, as training picks it; nil when no mode is enabled.
    public var startingId: String? {
        modes.first { $0.enabled && $0.id == activeId }?.id ?? modes.first { $0.enabled }?.id
    }

    /// Whether one more mode can be added.
    public var canAdd: Bool { modes.count < Self.maxModes }

    /// The page of `modes`, counting their passages in `passages`.
    public static func of(_ modes: [TrainMode], _ passages: [Passage], developerMode: Bool, activeId: String?) -> TrainModesPage {
        TrainModesPage(
            modes: modes.map {
                Line(
                    id: $0.id, name: $0.name, enabled: $0.enabled,
                    passages: TrainModePassages.count($0, passages, developerMode: developerMode))
            },
            activeId: activeId
        )
    }

    /// Reads the page. Disk work: run it through `Storage`.
    public static func load(_ parts: Storage.Parts) throws -> TrainModesPage {
        let settings = try parts.settings.read()
        return of(
            try parts.trainModes.all(), try TrainModePassages.unarchived(parts), developerMode: settings.developerMode,
            activeId: settings.activeTrainModeId)
    }

    /// A new enabled mode named `name`, made at `now` with the id `newId` gives; nil when the list
    /// already holds `maxModes` modes. Pure, so the limit is tested without a database.
    public static func newMode(_ modes: [TrainMode], _ name: String, now: Int64, newId: () -> String = RecordId.random) -> TrainMode? {
        guard modes.count < maxModes else { return nil }
        return TrainMode(id: newId(), updatedAt: now, name: name)
    }

    /// Adds a mode named `name` unless the page is full; returns whether it was added. Disk work:
    /// run it through `Storage`.
    @discardableResult
    public static func add(_ parts: Storage.Parts, _ name: String, now: Int64, newId: () -> String = RecordId.random) throws -> Bool {
        try parts.inTransaction {
            guard let mode = newMode(try parts.trainModes.all(), name, now: now, newId: newId) else { return false }
            _ = try parts.trainModes.save(mode)
            return true
        }
    }
}
