import Foundation

/// The part of the day a training session started in, named on the day screen.
public enum DayPart: Sendable {
    case morning, afternoon, evening, night

    private static let millisPerHour: Int64 = 3_600_000

    /// The part of `zone`'s day that `millis` falls in: morning from five, afternoon from twelve,
    /// evening from seventeen, night from twenty-two.
    public static func of(_ millis: Int64, zone: TimeZone) -> DayPart {
        let wall = millis + Int64(zone.secondsFromGMT(for: Date(timeIntervalSince1970: Double(millis) / 1000))) * 1000
        switch (wall % 86_400_000 + 86_400_000) % 86_400_000 / millisPerHour {
        case 5...11: return .morning
        case 12...16: return .afternoon
        case 17...21: return .evening
        default: return .night
        }
    }
}
