import Foundation

/// The calendar day a test counts for, in the person's own time zone: the day its last try
/// finished. Days are dates, never spans of milliseconds: a day around a daylight-saving change
/// lasts 23 or 25 hours, and a test late in the evening counts for that evening wherever the
/// phone is.
extension HistoryEntry {
    func day(_ zone: TimeZone) -> LocalDate { testDay(tries, createdAt: createdAt, zone: zone) }
}

/// The day of a test with `tries`, stored at `createdAt`, as `HistoryEntry.day` counts it.
func testDay(_ tries: [TestTry], createdAt: Int64, zone: TimeZone) -> LocalDate {
    LocalDate.of(tries.last?.finishedAt ?? createdAt, in: zone)
}
