/// A month of a year with no day, time or zone, as Android's `YearMonth`: the calendar shows one.
public struct YearMonth: Hashable, Comparable, Sendable, CustomStringConvertible {
    public let year: Int

    /// 1 to 12.
    public let month: Int

    /// The month `month` (1 to 12) of `year`; another number is refused.
    public init(year: Int, month: Int) throws(InvalidValue) {
        guard (1...12).contains(month) else { throw InvalidValue("no month \(year)-\(month)") }
        self.year = year
        self.month = month
    }

    private init(checked year: Int, _ month: Int) {
        self.year = year
        self.month = month
    }

    /// The month `date` falls in.
    public static func of(_ date: LocalDate) -> YearMonth { YearMonth(checked: date.year, date.month) }

    /// The month's first day.
    private var first: LocalDate {
        // The month is 1 to 12 by every init, so its first day always exists.
        (try? LocalDate(year: year, month: month, day: 1)) ?? LocalDate(epochDay: 0)
    }

    /// How many days the month has.
    public var length: Int { Int(first.plusMonths(1).epochDay - first.epochDay) }

    /// The month's day `day`, kept within 1 to `length`.
    public func atDay(_ day: Int) -> LocalDate { first.plusDays(Int64(Swift.min(Swift.max(day, 1), length) - 1)) }

    /// The month's last day.
    public var atEnd: LocalDate { atDay(length) }

    /// Every day of the month, the first first.
    public var days: [LocalDate] { (0..<length).map { first.plusDays(Int64($0)) } }

    public static func < (lhs: YearMonth, rhs: YearMonth) -> Bool { (lhs.year, lhs.month) < (rhs.year, rhs.month) }

    /// As Android writes it: 2026-03.
    public var description: String { month < 10 ? "\(year)-0\(month)" : "\(year)-\(month)" }

    /// The month Android's `YearMonth.toString` wrote as `text`, "2026-03"; nil for anything else.
    public static func parse(_ text: String) -> YearMonth? {
        let parts = text.split(separator: "-", omittingEmptySubsequences: false)
        guard parts.count == 2, parts[1].count == 2, let year = Int(parts[0]), let month = Int(parts[1]) else { return nil }
        return try? YearMonth(year: year, month: month)
    }
}
