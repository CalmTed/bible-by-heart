/// How far levels rise by themselves: up to `level`, never past it. `rawValue` is what is stored,
/// never renamed.
public enum LevelTarget: String, CaseIterable, Sendable {
    /// The address of the passage, known from its text.
    case address

    /// The text typed with the next words in sight.
    case words

    /// Every level, the whole text typed by hand.
    case whole

    public var level: PassageLevel {
        switch self {
        case .address: .two
        case .words: .four
        case .whole: .five
        }
    }

    /// The target until the person chooses one.
    public static let unchosen = LevelTarget.address

    public var code: String { rawValue }

    public static func of(_ code: String) -> LevelTarget? { LevelTarget(rawValue: code) }

    /// The target of a person whose passages earned levels before there was one, the highest of
    /// them `earned`: the lowest that reaches it. Nil when `unchosen` does.
    public static func reaching(_ earned: PassageLevel) -> LevelTarget? {
        allCases.first { $0.level >= earned }.flatMap { $0 == unchosen ? nil : $0 }
    }
}
