/// The five levels of a passage, from recognizing it to typing it whole. `rawValue` is what is
/// stored.
public enum PassageLevel: Int, CaseIterable, Comparable, Sendable {
    case one = 1
    case two = 2
    case three = 3
    case four = 4
    case five = 5

    public var number: Int { rawValue }

    public static func of(_ number: Int) -> PassageLevel? { PassageLevel(rawValue: number) }

    public static func < (lhs: PassageLevel, rhs: PassageLevel) -> Bool { lhs.rawValue < rhs.rawValue }
}
