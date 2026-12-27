import Foundation

/// A calendar date with no time or zone, counted as days from 1970-01-01, as Android's
/// `LocalDate.toEpochDay` counts them, so a day stored by either app reads the same.
public struct LocalDate: Hashable, Comparable, Sendable, CustomStringConvertible {
    /// The earliest date, the one Android's `LocalDate.MIN` is: before every day trained.
    public static let min = LocalDate(epochDay: -365_243_219_162)

    private static let millisPerDay: Int64 = 86_400_000

    public let epochDay: Int64

    public init(epochDay: Int64) { self.epochDay = epochDay }

    /// The date `day` of `month` (1 to 12) in `year`; a day the month does not have is refused.
    public init(year: Int, month: Int, day: Int) throws(InvalidValue) {
        guard (1...12).contains(month), day >= 1, day <= Self.length(month: month, year: year) else {
            throw InvalidValue("no date \(year)-\(month)-\(day)")
        }
        // Days from 0000-03-01, counted in 400-year eras that start in March, so a leap day ends a year.
        let y = Int64(month <= 2 ? year - 1 : year)
        let era = (y >= 0 ? y : y - 399) / 400
        let yearOfEra = y - era * 400
        let dayOfYear = (153 * Int64((month + 9) % 12) + 2) / 5 + Int64(day) - 1
        let dayOfEra = yearOfEra * 365 + yearOfEra / 4 - yearOfEra / 100 + dayOfYear
        epochDay = era * 146_097 + dayOfEra - 719_468
    }

    public var year: Int { civil.year }

    /// 1 to 12.
    public var month: Int { civil.month }

    /// 1 to 31.
    public var day: Int { civil.day }

    public func plusDays(_ days: Int64) -> LocalDate { LocalDate(epochDay: epochDay + days) }

    /// This date `months` later, as Android's `plusMonths` gives it: a day the month does not
    /// have becomes its last (31 January plus a month is 28 or 29 February).
    public func plusMonths(_ months: Int) -> LocalDate {
        let date = civil
        let counted = date.year * 12 + (date.month - 1) + months
        let year = counted >= 0 ? counted / 12 : (counted - 11) / 12
        let month = counted - year * 12 + 1
        let day = Swift.min(date.day, Self.length(month: month, year: year))
        // The day is within the month by the line above, so the date always exists.
        return (try? LocalDate(year: year, month: month, day: day)) ?? self
    }

    /// The date `at` epoch milliseconds falls on in `zone`.
    public static func of(_ at: Int64, in zone: TimeZone) -> LocalDate {
        let offset = Int64(zone.secondsFromGMT(for: Date(timeIntervalSince1970: Double(at) / 1000))) * 1000
        let local = at + offset
        let day = local / millisPerDay
        return LocalDate(epochDay: local % millisPerDay < 0 ? day - 1 : day)
    }

    /// The first millisecond of this date in `zone`: midnight, or an hour later where the clocks jump over it.
    public func start(in zone: TimeZone) -> Int64 {
        let local = epochDay * Self.millisPerDay
        let guess = local - Int64(zone.secondsFromGMT(for: Date(timeIntervalSince1970: Double(local) / 1000))) * 1000
        let first = local - Int64(zone.secondsFromGMT(for: Date(timeIntervalSince1970: Double(guess) / 1000))) * 1000
        // West of Greenwich a midnight jumped over reads as the hour before it, still the day before.
        return Self.of(first, in: zone) < self ? guess : first
    }

    public static func < (lhs: LocalDate, rhs: LocalDate) -> Bool { lhs.epochDay < rhs.epochDay }

    /// The day of the week, 1 for Monday to 7 for Sunday.
    public var dayOfWeek: Int {
        // 1970-01-01, epoch day 0, was a Thursday.
        let sinceMonday = (epochDay + 3) % 7
        return Int(sinceMonday < 0 ? sinceMonday + 7 : sinceMonday) + 1
    }

    /// The date Android's `LocalDate.toString` wrote as `text`, "2026-03-20"; nil for anything else.
    public static func parse(_ text: String) -> LocalDate? {
        let parts = text.split(separator: "-", omittingEmptySubsequences: false)
        guard parts.count == 3, parts[1].count == 2, parts[2].count == 2, let year = Int(parts[0]), let month = Int(parts[1]),
            let day = Int(parts[2])
        else { return nil }
        return try? LocalDate(year: year, month: month, day: day)
    }

    /// As Android writes it: 2026-03-20.
    public var description: String {
        let date = civil
        let month = date.month < 10 ? "0\(date.month)" : "\(date.month)"
        let day = date.day < 10 ? "0\(date.day)" : "\(date.day)"
        return "\(date.year)-\(month)-\(day)"
    }

    private var civil: (year: Int, month: Int, day: Int) {
        let z = epochDay + 719_468
        let era = (z >= 0 ? z : z - 146_096) / 146_097
        let dayOfEra = z - era * 146_097
        let yearOfEra = (dayOfEra - dayOfEra / 1460 + dayOfEra / 36524 - dayOfEra / 146_096) / 365
        let dayOfYear = dayOfEra - (365 * yearOfEra + yearOfEra / 4 - yearOfEra / 100)
        let shifted = (5 * dayOfYear + 2) / 153
        let day = dayOfYear - (153 * shifted + 2) / 5 + 1
        let month = shifted < 10 ? shifted + 3 : shifted - 9
        let year = yearOfEra + era * 400 + (month <= 2 ? 1 : 0)
        return (Int(year), Int(month), Int(day))
    }

    private static func length(month: Int, year: Int) -> Int {
        switch month {
        case 2: (year % 4 == 0 && year % 100 != 0) || year % 400 == 0 ? 29 : 28
        case 4, 6, 9, 11: 30
        default: 31
        }
    }
}
