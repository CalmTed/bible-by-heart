/// `ms` as hours, minutes and seconds, "01:05:09"; the hours grow past two digits when they need to.
public func clockTime(_ ms: Int64) -> String {
    let seconds = max(0, ms) / 1000
    return "\(twoDigits(seconds / 3600)):\(twoDigits(seconds / 60 % 60)):\(twoDigits(seconds % 60))"
}

/// A change shown beside its number: "+3" when it grew or stayed, "-2" when it fell.
public func signed(_ change: Int) -> String { change >= 0 ? "+\(change)" : "\(change)" }

private func twoDigits(_ value: Int64) -> String { value < 10 ? "0\(value)" : "\(value)" }
