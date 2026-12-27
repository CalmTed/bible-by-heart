/// A duration split for display: whole `hours`, the `minutes` left and the `seconds` left. From an
/// hour on the seconds are dropped and the minutes rounded to the nearest; below it the seconds are
/// rounded to the nearest.
public struct ShownDuration: Equatable, Sendable {
    public let hours: Int64
    public let minutes: Int64
    public let seconds: Int64

    public init(hours: Int64, minutes: Int64, seconds: Int64) {
        self.hours = hours
        self.minutes = minutes
        self.seconds = seconds
    }
}

/// `ms` split for display: under a minute only seconds, then minutes and seconds, from an hour on hours and minutes.
public func shownDuration(_ ms: Int64) -> ShownDuration {
    let seconds = (max(0, ms) + msPerSecond / 2) / msPerSecond
    if seconds < secondsPerHour {
        return ShownDuration(hours: 0, minutes: seconds / secondsPerMinute, seconds: seconds % secondsPerMinute)
    }
    let minutes = (seconds + secondsPerMinute / 2) / secondsPerMinute
    return ShownDuration(hours: minutes / minutesPerHour, minutes: minutes % minutesPerHour, seconds: 0)
}

private let msPerSecond: Int64 = 1_000
private let secondsPerMinute: Int64 = 60
private let minutesPerHour: Int64 = 60
private let secondsPerHour: Int64 = secondsPerMinute * minutesPerHour
