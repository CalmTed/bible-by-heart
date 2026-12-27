/// The kinds of test. The tens say the passage level a test belongs to; the second kind of a
/// level ends in 1, level 3's "in order" kind in 2. `rawValue` is what is stored.
public enum TestLevel: Int, CaseIterable, Sendable {
    case l10 = 10
    case l11 = 11
    case l20 = 20
    case l21 = 21
    case l30 = 30
    case l32 = 32
    case l40 = 40
    case l50 = 50

    public var code: Int { rawValue }

    public var passageLevel: PassageLevel {
        switch self {
        case .l10, .l11: .one
        case .l20, .l21: .two
        case .l30, .l32: .three
        case .l40: .four
        case .l50: .five
        }
    }

    public static func of(_ code: Int) -> TestLevel? { TestLevel(rawValue: code) }
}
