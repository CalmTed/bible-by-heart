/// The time trained on each calendar day, in the person's own time zone, for the calendar. A day
/// with any test is trained, even when its tests took no time. A test counts for its `day`, with
/// all its tries (`timeMs`).
public struct TrainedTime: Sendable {
    /// The shade of a trained day with the least time, so every trained day stays visible.
    public static let leastShade: Float = 0.05

    private let byDay: [LocalDate: Int64]

    /// The days trained, oldest first, for the nearest day or month either way.
    private let sorted: [LocalDate]

    private let most: Int64

    private init(_ byDay: [LocalDate: Int64]) {
        self.byDay = byDay
        sorted = byDay.keys.sorted()
        most = byDay.values.max() ?? 0
    }

    /// The time of each day of `history`.
    public static func of(_ history: HistoryDays) -> TrainedTime { TrainedTime(history.time) }

    /// Whether any test counts for `day`.
    public func trained(_ day: LocalDate) -> Bool { byDay[day] != nil }

    /// How strongly `day` is shaded, from `leastShade` for the shortest training up to 1 for the
    /// longest day ever trained; 0 for a day not trained.
    public func shade(_ day: LocalDate) -> Float {
        guard let time = byDay[day] else { return 0 }
        return Self.leastShade + (1 - Self.leastShade) * (most > 0 ? Float(time) / Float(most) : 0)
    }

    /// The nearest month before `month` with a day trained, nil when there is none.
    public func monthBefore(_ month: YearMonth) -> YearMonth? { dayBefore(month.atDay(1)).map(YearMonth.of) }

    /// The nearest month after `month` with a day trained, nil when there is none.
    public func monthAfter(_ month: YearMonth) -> YearMonth? { dayAfter(month.atEnd).map(YearMonth.of) }

    /// The nearest day trained before `day`, nil when there is none.
    public func dayBefore(_ day: LocalDate) -> LocalDate? { sorted.last { $0 < day } }

    /// The nearest day trained after `day`, nil when there is none.
    public func dayAfter(_ day: LocalDate) -> LocalDate? { sorted.first { $0 > day } }
}
