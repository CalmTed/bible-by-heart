import Foundation

/// The calendar day a screen shows as today: its `date` in the phone's time zone, `zone`.
public struct ShownDay: Equatable, Sendable {
    public let date: LocalDate
    public let zone: TimeZone

    /// The day `now` falls on in `zone`.
    public init(at now: Int64, in zone: TimeZone) {
        date = LocalDate.of(now, in: zone)
        self.zone = zone
    }

    /// The milliseconds from `now` until the next day begins; at least one.
    public func endsIn(_ now: Int64) -> Int64 { max(date.plusDays(1).start(in: zone) - now, 1) }
}
