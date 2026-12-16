/// A time of day with no date or zone, to the second, written as Android's `LocalTime` writes
/// it ("08:00", "19:30:15"), so a stored time reads the same in either app.
public struct LocalTime: Hashable, Comparable, Sendable, CustomStringConvertible {
    public let hour: Int
    public let minute: Int
    public let second: Int

    public init(hour: Int, minute: Int, second: Int = 0) throws(InvalidValue) {
        guard (0..<24).contains(hour), (0..<60).contains(minute), (0..<60).contains(second) else {
            throw InvalidValue("no time \(hour):\(minute):\(second)")
        }
        self.init(checked: hour, minute, second)
    }

    /// For the app's own constants, whose parts are in range.
    init(checked hour: Int, _ minute: Int, _ second: Int = 0) {
        self.hour = hour
        self.minute = minute
        self.second = second
    }

    /// The time written as "HH:mm" or "HH:mm:ss"; nil for any other text.
    public static func parse(_ text: String) -> LocalTime? {
        let parts = text.split(separator: ":", omittingEmptySubsequences: false)
        guard parts.count == 2 || parts.count == 3 else { return nil }
        var numbers: [Int] = []
        for part in parts {
            guard part.count == 2, part.allSatisfy({ $0.isASCII && $0.isNumber }), let number = Int(part) else { return nil }
            numbers.append(number)
        }
        return try? LocalTime(hour: numbers[0], minute: numbers[1], second: numbers.count == 3 ? numbers[2] : 0)
    }

    public static func < (lhs: LocalTime, rhs: LocalTime) -> Bool {
        (lhs.hour, lhs.minute, lhs.second) < (rhs.hour, rhs.minute, rhs.second)
    }

    /// The seconds are written only when there are any, as Android does.
    public var description: String {
        let start = "\(Self.twoDigits(hour)):\(Self.twoDigits(minute))"
        return second == 0 ? start : "\(start):\(Self.twoDigits(second))"
    }

    private static func twoDigits(_ number: Int) -> String { number < 10 ? "0\(number)" : "\(number)" }
}
