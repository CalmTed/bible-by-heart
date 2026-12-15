/// The levels `from` to `to`, both included; all five unless narrowed.
public struct LevelRange: Hashable, Sendable {
    public let from: PassageLevel
    public let to: PassageLevel

    /// All five levels.
    public init() {
        self.init(checked: .one, .five)
    }

    public init(_ from: PassageLevel, _ to: PassageLevel) throws(InvalidValue) {
        guard from <= to else { throw InvalidValue("range from \(from) to \(to)") }
        self.init(checked: from, to)
    }

    private init(checked from: PassageLevel, _ to: PassageLevel) {
        self.from = from
        self.to = to
    }

    public func contains(_ level: PassageLevel) -> Bool { (from...to).contains(level) }

    /// The range a tap on `level` makes: a level outside it stretches the nearer end out to it; a
    /// level inside it pulls the nearer end in to it, the upper end when both are as near.
    public func tapped(_ level: PassageLevel) -> LevelRange {
        if level < from { return LevelRange(checked: level, to) }
        if level > to { return LevelRange(checked: from, level) }
        if level.rawValue - from.rawValue < to.rawValue - level.rawValue { return LevelRange(checked: level, to) }
        return LevelRange(checked: from, level)
    }

    /// The smallest range that holds every level not in `hidden`, for a filter stored as levels
    /// hidden one by one; all five when every level is hidden.
    public static func around(_ hidden: Set<PassageLevel>) -> LevelRange {
        let shown = PassageLevel.allCases.filter { !hidden.contains($0) }
        guard let first = shown.first, let last = shown.last else { return LevelRange() }
        return LevelRange(checked: first, last)
    }
}
