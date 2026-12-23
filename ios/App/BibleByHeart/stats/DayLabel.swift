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

/// The moment `at` as "14 Nov, 09:30", with the year in it when it is not the year of `now`.
func momentLabel(_ at: Int64, now: Date, locale: Locale) -> String {
    let moment = Date(timeIntervalSince1970: TimeInterval(at) / 1000)
    let sameYear = Calendar.current.isDate(moment, equalTo: now, toGranularity: .year)
    let format = DateFormatter()
    format.locale = locale
    format.dateFormat = sameYear ? "d MMM, HH:mm" : "d MMM yyyy, HH:mm"
    return format.string(from: moment)
}
