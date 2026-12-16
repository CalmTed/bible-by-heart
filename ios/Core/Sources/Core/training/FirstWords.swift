/// Level 2's second kind, finding a passage by typing its first words: the `passages` it can be
/// found among, the right one included. From `from` letters typed, at most `shownCount` passages
/// whose text starts with what is typed rise to be picked, in the order of `passages`; case is
/// ignored.
public struct FirstWords: Hashable, Sendable {
    /// A passage that can be found: its id and its whole text.
    public struct Found: Hashable, Sendable {
        public let passageId: String
        public let text: String

        public init(passageId: String, text: String) {
            self.passageId = passageId
            self.text = text
        }
    }

    public let passages: [Found]

    public init(_ passages: [Found]) { self.passages = passages }

    /// The passages that start with `typed`; none while fewer than `from` letters are typed.
    public func found(_ typed: String) -> [Found] {
        let start = Utf16.units(typed)
        guard start.count >= Self.from else { return [] }
        return Array(passages.lazy.filter { Self.starts(Utf16.units($0.text), with: start) }.prefix(Self.shownCount))
    }

    /// The text of the passage `passageId`, or nil when it cannot be found here.
    public func textOf(_ passageId: String) -> String? { passages.first { $0.passageId == passageId }?.text }

    /// Whether `units` begin with `start`, case ignored letter by letter: two letters are one
    /// when their uppercase or their lowercase is.
    private static func starts(_ units: [UInt16], with start: [UInt16]) -> Bool {
        guard units.count >= start.count else { return false }
        return zip(units, start).allSatisfy {
            $0 == $1 || uppercased($0) == uppercased($1) || Utf16.lowercased($0) == Utf16.lowercased($1)
        }
    }

    /// The uppercase of one unit when it is one unit, else the unit itself.
    private static func uppercased(_ unit: UInt16) -> UInt16 {
        guard let scalar = Unicode.Scalar(unit) else { return unit }
        let upper = scalar.properties.uppercaseMapping.utf16
        return upper.count == 1 ? upper[upper.startIndex] : unit
    }

    /// How many letters are typed before any passage rises.
    public static let from = 2

    /// How many found passages rise at most.
    public static let shownCount = 3

    /// How many characters a found passage shows past a typed part that reaches the usual cut.
    private static let moreThanTyped = 20

    /// What a found passage shows of its `text`: its start, cut with "..." past
    /// `TestRules.optionTextMaxLength` characters, yet never shorter than the `typed` part.
    public static func shown(_ text: String, typed: String = "") -> String {
        let units = Utf16.units(text)
        if units.count < TestRules.optionTextMaxLength { return text }
        let length = max(TestRules.optionTextMaxLength, typed.utf16.count + moreThanTyped)
        if length >= units.count { return text }
        return Utf16.string(Utf16.trimmed(Array(units.prefix(length))).dropLast()) + "..."
    }
}
