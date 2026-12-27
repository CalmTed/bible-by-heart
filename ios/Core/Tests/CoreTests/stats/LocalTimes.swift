import Core
import Foundation
import XCTest

/// Moments and dates written as on a wall clock, for the tests that count days in a zone.
enum LocalTimes {
    static func kyiv() throws -> TimeZone { try zone("Europe/Kyiv") }

    static func zone(_ id: String) throws -> TimeZone { try XCTUnwrap(TimeZone(identifier: id)) }

    /// The date of "2026-12-07".
    static func date(_ text: String) throws -> LocalDate {
        let parts = text.split(separator: "-").compactMap { Int($0) }
        guard parts.count == 3 else { throw FixtureError("not a date: \(text)") }
        return try LocalDate(year: parts[0], month: parts[1], day: parts[2])
    }

    /// The epoch milliseconds of "2026-12-07T20:00" in `zone`, an hour that exists there.
    static func at(_ text: String, _ zone: TimeZone) throws -> Int64 {
        let halves = text.split(separator: "T").map(String.init)
        let clock = halves.count == 2 ? halves[1].split(separator: ":").compactMap { Int($0) } : []
        guard clock.count == 2 else { throw FixtureError("not a moment: \(text)") }
        let wall = try date(halves[0]).epochDay * 86_400_000 + Int64(clock[0] * 60 + clock[1]) * 60_000
        // The offset the zone has at that wall time, found from a guess a day's offset apart at most.
        let guess = wall - Int64(zone.secondsFromGMT(for: Date(timeIntervalSince1970: Double(wall) / 1000))) * 1000
        return wall - Int64(zone.secondsFromGMT(for: Date(timeIntervalSince1970: Double(guess) / 1000))) * 1000
    }
}
