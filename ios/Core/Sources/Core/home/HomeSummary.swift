import Foundation

/// What home shows besides its ways on: whether there are passages to train, the days trained in
/// a row, this `week` (nil when it could not be read), and the train modes Train offers to choose
/// from, which are listed only when there is more than one turned on; `activeTrainModeId` is the
/// one chosen last. `milestone` is what was reached today, celebrated in place of the week's
/// summary line; nil for none or when it could not be read. `haptics` when the person lets the
/// app vibrate.
public struct HomeSummary: Hashable, Sendable {
    public var hasPassages: Bool
    public var streak: Streak
    public var trainModes: [HomeTrainMode]
    public var activeTrainModeId: String?
    public var week: HomeWeek?
    public var milestone: Milestone?
    public var haptics: Bool

    public init(
        hasPassages: Bool,
        streak: Streak,
        trainModes: [HomeTrainMode] = [],
        activeTrainModeId: String? = nil,
        week: HomeWeek? = nil,
        milestone: Milestone? = nil,
        haptics: Bool = true
    ) {
        self.hasPassages = hasPassages
        self.streak = streak
        self.trainModes = trainModes
        self.activeTrainModeId = activeTrainModeId
        self.week = week
        self.milestone = milestone
        self.haptics = haptics
    }

    /// Train asks which train mode to start with.
    public var choosesTrainMode: Bool { trainModes.count > 1 }

    /// Reads the summary as of `now` in `zone`. Disk work: run it through `Storage`.
    public static func load(_ parts: Storage.Parts, now: Int64, zone: TimeZone) throws -> HomeSummary {
        let modes = try parts.trainModes.all().filter(\.enabled)
        let settings = try parts.settings.read()
        // The passages are read whole only when there are modes to count them for.
        var listed: [HomeTrainMode] = []
        if modes.count > 1 {
            listed = HomeTrainMode.listOf(modes, try TrainModePassages.unarchived(parts), developerMode: settings.developerMode)
        }
        let today = LocalDate.of(now, in: zone)
        let history = try parts.history.days(zone, testsFrom: WeekTotals.monday(today))
        // Deleted passages count too, as their tests still do; when a stored passage cannot be
        // read, what needs them is left out rather than home.
        let passages: [Passage]?
        do {
            passages = try parts.passages.allWithDeleted()
        } catch is StoredDataError {
            passages = nil
        }
        let hasPassages = try !parts.passages.isEmpty()
        let copiedAt = try parts.device.oldAppCopiedAt()
        let movedAt = try parts.device.oldAppMovedAt()
        var summary = of(history, hasPassages: hasPassages, copiedAt: copiedAt, movedAt: movedAt, now: now, zone: zone)
        summary.trainModes = listed
        summary.activeTrainModeId = settings.activeTrainModeId
        summary.week = try week(history, passages, settings.weeklyMetric, today)
        summary.milestone = passages.flatMap { Milestone.of(history, $0, summary.streak, now: now, zone: zone) }
        summary.haptics = settings.haptics
        return summary
    }

    /// The week of `today` in `metric`. Verses are counted from `passages`; nil when they are
    /// needed and could not be read.
    private static func week(_ history: HistoryDays, _ passages: [Passage]?, _ metric: WeeklyMetric, _ today: LocalDate) throws -> HomeWeek?
    {
        let counted: [Passage]
        if metric == .verses {
            guard let passages else { return nil }
            counted = passages
        } else {
            counted = []
        }
        return HomeWeek(days: try WeekTotals.of(history, counted, metric, today: today), metric: metric, today: today)
    }

    /// Stores the train mode `id` as the one a session starts with. Disk work: run it through `Storage`.
    public static func chooseTrainMode(_ parts: Storage.Parts, _ id: String) throws {
        try parts.inTransaction {
            var settings = try parts.settings.read()
            settings.activeTrainModeId = id
            try parts.settings.save(settings)
        }
    }

    /// The summary of `history`, the days trained in `zone`, as of `now`. When only the old
    /// app's daily copy was moved, made at `copiedAt` and moved at `movedAt`, the time between
    /// them counts as trained, so the person keeps the days in a row they had.
    public static func of(
        _ history: HistoryDays,
        hasPassages: Bool,
        copiedAt: Int64?,
        movedAt: Int64?,
        now: Int64,
        zone: TimeZone
    ) -> HomeSummary {
        let today = LocalDate.of(now, in: zone)
        return HomeSummary(
            hasPassages: hasPassages, streak: streak(history, copiedAt: copiedAt, movedAt: movedAt, today: today, zone: zone))
    }

    /// The days of `history` in a row as of `today`, the old app's time kept as `of` says.
    public static func streak(_ history: HistoryDays, copiedAt: Int64?, movedAt: Int64?, today: LocalDate, zone: TimeZone) -> Streak {
        let kept = copiedAt.flatMap { copied in movedAt.map { OldAppCopy.keptSpan(copiedAt: copied, movedAt: $0) } }
        return TrainedDays.of(history, zone, kept: kept).streak(today)
    }
}

/// A train mode as Train lists it: its name and how many passages a session of it takes.
public struct HomeTrainMode: Hashable, Sendable {
    public let id: String
    public let name: String
    public let passages: Int

    public init(id: String, name: String, passages: Int) {
        self.id = id
        self.name = name
        self.passages = passages
    }

    /// The turned-on ones of `modes`, in their order, each with what it takes of `passages`.
    public static func listOf(_ modes: [TrainMode], _ passages: [Passage], developerMode: Bool) -> [HomeTrainMode] {
        modes.filter(\.enabled).map {
            HomeTrainMode(id: $0.id, name: $0.name, passages: TrainModePassages.count($0, passages, developerMode: developerMode))
        }
    }
}
