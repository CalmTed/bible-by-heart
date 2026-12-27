/// The text of a level 3 test as its card shows it, word by word: the words put back read as the
/// rest, a gap still empty is a line as wide as its word (a phrase's, a line under each of its
/// words), the next one to fill a thick amber line. A missing word is never in the text while its
/// gap is empty, only its width, so it cannot be read out or copied before it is put back. The
/// card draws these pieces; this says what each one is.
public enum GapText {
    /// How a word of the card shows.
    public enum Look: Hashable, Sendable {
        /// Read as the rest: never missing, or put back.
        case word
        /// Its word in an amber ring, as the right answer to a wrong pick.
        case ringed
        /// A thin line as wide as the word.
        case empty
        /// The thick amber line of the gap to fill next.
        case next
        /// Room as wide as the word, no line: its word is on its way in.
        case held
    }

    /// One word of the passage and how it shows; a gap's word gives only its width.
    public struct Piece: Hashable, Sendable {
        public let word: String
        public let look: Look

        public init(_ word: String, _ look: Look) {
            self.word = word
            self.look = look
        }
    }

    /// The `pieces` to show, one for each word, and the word index where the next gap to fill
    /// starts, if one is left.
    public struct Shown: Hashable, Sendable {
        public let pieces: [Piece]
        public let next: Int?
    }

    /// `gaps` with the first `filled` of their order put back. The gap at `ringed` shows its word
    /// in an amber ring, as the right answer to a wrong pick; the one at `landing` is held empty,
    /// with no line, while its word is on its way in.
    public static func of(_ gaps: Gaps, filled: Int, ringed: Int? = nil, landing: Int? = nil) -> Shown {
        var next: Int?
        let pieces = gaps.words.enumerated().map { index, word -> Piece in
            guard let gap = gaps.gapOf(index) else { return Piece(word, .word) }
            if gap < filled && gap != landing { return Piece(word, .word) }
            if gap == ringed { return Piece(word, .ringed) }
            // A phrase's gap is a line under each of its words; the next gap is found at its first.
            if gap == filled && next == nil { next = index }
            if gap == landing { return Piece(word, .held) }
            return Piece(word, gap == filled ? .next : .empty)
        }
        return Shown(pieces: pieces, next: next)
    }
}
