import Foundation

/// How many passages, and their verses, a group of passages holds.
public struct PassageCount: Hashable, Sendable {
    public let passages: Int
    public let verses: Int

    public init(_ passages: Int, _ verses: Int) {
        self.passages = passages
        self.verses = verses
    }

    public static func of(_ passages: [Passage]) -> PassageCount {
        PassageCount(passages.count, passages.reduce(0) { $0 + $1.address.verseCount(Numbering.of($1.translationId)) })
    }
}

/// The days trained, for the stats screen's days card: the days `inARow` as home counts them, the
/// `longest` run ever, how many days were `trained` in all, and the verses of the `recent` days, the
/// oldest first and today last, for the heatmap.
public struct StatsDays: Hashable, Sendable {
    public let inARow: Int
    public let longest: Int
    public let trained: Int
    public let recent: [DayTotal]

    public init(inARow: Int, longest: Int, trained: Int, recent: [DayTotal]) {
        self.inARow = inARow
        self.longest = longest
        self.trained = trained
        self.recent = recent
    }
}

/// What the stats screen shows: the `totals` of all training, the `days` trained, and the passages
/// kept (archived ones too) set to train at each level, every level listed.
public struct StatsSummary: Hashable, Sendable {
    public let totals: AppTotals
    public let days: StatsDays
    public let byLevel: [PassageLevel: PassageCount]
    public let records: StatsRecords
    /// The weakest passages worth repeating soon, at most `StatsRepeat.shown`.
    public let repeatPassages: [RepeatPassage]
    /// The day the summary is of, in the phone's time zone.
    public let today: LocalDate

    public init(
        totals: AppTotals,
        days: StatsDays,
        byLevel: [PassageLevel: PassageCount],
        records: StatsRecords,
        repeatPassages: [RepeatPassage],
        today: LocalDate
    ) {
        self.totals = totals
        self.days = days
        self.byLevel = byLevel
        self.records = records
        self.repeatPassages = repeatPassages
        self.today = today
    }

    /// How many weeks of days the heatmap may show, the current one included.
    public static let heatmapWeeks = 53

    /// Reads the summary as of `now` in `zone`, passage addresses named as `interfaceLanguage`
    /// says for own text. Disk work: run it through `Storage`.
    public static func load(_ parts: Storage.Parts, _ interfaceLanguage: BookNameLanguage, now: Int64, zone: TimeZone) throws
        -> StatsSummary
    {
        let history = try parts.history.days(zone, testsFrom: heatmapStart(LocalDate.of(now, in: zone)))
        let passages = try parts.passages.allWithDeleted()
        let latest = try parts.history.latestSessions(passages.filter { !$0.deleted }.map(\.id))
        let copiedAt = try parts.device.oldAppCopiedAt()
        let movedAt = try parts.device.oldAppMovedAt()
        let kept = copiedAt.flatMap { copied in movedAt.map { OldAppCopy.keptSpan(copiedAt: copied, movedAt: $0) } }
        let repeated = passages.filter { latest[$0.id] != nil }
        return try of(
            history, latest, passages, kept: kept, now: now, zone: zone,
            textOf: try textsToLearn(parts, repeated), nameOf: FinishSummary.nameOf(interfaceLanguage)
        )
    }

    /// The first day the heatmap of `today` shows.
    private static func heatmapStart(_ today: LocalDate) -> LocalDate { today.plusDays(-Int64(heatmapWeeks * 7 - 1)) }

    /// The summary of `history` and `passages`, deleted ones too, as of `now` in `zone`; `history`
    /// holds the tests of the heatmap's days, `latest` each passage's tests of its last session
    /// (see `StatsRepeat.of`). `kept` is time that counts as trained as home counts it (see
    /// `TrainedDays.of`). A deleted passage's tests still count their verses on their day; the
    /// passage itself is in no level. `textOf` gives a passage's text for the words that
    /// slipped, `nameOf` its address as shown.
    public static func of(
        _ history: HistoryDays,
        _ latest: [String: [HistoryEntry]],
        _ passages: [Passage],
        kept: ClosedRange<Int64>?,
        now: Int64,
        zone: TimeZone,
        textOf: (Passage) -> String,
        nameOf: (Passage) -> String
    ) throws -> StatsSummary {
        let today = LocalDate.of(now, in: zone)
        let trainedDays = TrainedDays.of(history, zone, kept: kept)
        let start = heatmapStart(today)
        let recent = (0...(today.epochDay - start.epochDay)).map { start.plusDays($0) }
        let keptPassages = passages.filter { !$0.deleted }
        var byLevel: [PassageLevel: PassageCount] = [:]
        for level in PassageLevel.allCases {
            byLevel[level] = PassageCount.of(keptPassages.filter { $0.level == level })
        }
        let streak = trainedDays.streak(today)
        return StatsSummary(
            totals: AppTotals.of(history, passages, now: now, zone: zone),
            days: StatsDays(
                inARow: streak.days,
                longest: trainedDays.bestRun()?.days ?? 0,
                trained: trainedDays.count,
                recent: try WeekTotals.days(history, passages, .verses, recent)
            ),
            byLevel: byLevel,
            records: StatsRecords.of(history, passages, streak, now: now, zone: zone, nameOf: nameOf),
            repeatPassages: StatsRepeat.of(latest, passages, textOf: textOf, nameOf: nameOf),
            today: today
        )
    }
}
