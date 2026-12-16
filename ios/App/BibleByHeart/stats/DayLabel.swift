import Core
import Foundation

/// `day` as a person reads it in `locale`: "16 December", with the year only when it is not the
/// year of `today`.
func dayLabel(_ day: LocalDate, today: LocalDate, locale: Locale) -> String {
    let format = DateFormatter()
    format.locale = locale
    format.timeZone = .current
    format.dateFormat = day.year == today.year ? "d MMMM" : "d MMMM yyyy"
    return format.string(from: Date(timeIntervalSince1970: TimeInterval(day.start(in: .current)) / 1000))
}
