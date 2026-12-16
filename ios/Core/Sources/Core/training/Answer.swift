/// What the person gave as the answer to a test: one of its options, an address picked in the
/// address picker, a passage found by its first words, a missing word put into a gap, a word
/// taken while typing, the typed passage, or text put into its field at once.
public enum Answer: Hashable, Sendable {
    case option(Int)

    case at(Address)

    case found(passageId: String)

    /// The bank's word at passage index `word`, put into gap number `gap` of the gaps' order.
    case word(gap: Int, word: Int)

    /// The `word` taken from the row of a typed passage's words, with `typed` in the field.
    case taken(typed: String, word: String)

    /// The whole passage typed, as its text.
    case typed(String)

    /// Text put into the field at once, pasted or a whole word suggested, with `typed` in the
    /// field before it.
    case pasted(typed: String)

    /// Whether the answer fills the text in, before the address is asked.
    public var fills: Bool {
        switch self {
        case .word, .taken, .typed, .pasted: true
        case .option, .at, .found: false
        }
    }
}
