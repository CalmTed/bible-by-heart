/// Level 4's and level 5's typing: the asked `text` typed out from `start`, the opening words a
/// test gives instead of the address, or nothing. A part of a longer passage has the sentences
/// around it, `before` and `after`, shown quiet as they are read; empty where the part starts or
/// ends the passage. The part's words start at the passage's word `firstWord`.
///
/// At level 4 a word is typed by hand or taken from the row of the passage's own words that start
/// with what is typed; a word taken where another stands is a wrong answer, letters that do not
/// fit are only shown as such. At level 5, which has `cuts`, the text is typed by hand only and
/// checked: a check that misses cuts it back to its right part and the next letter, at most
/// `cuts` times; the miss after that is a wrong answer.
///
/// What is typed is split on single spaces, as a field holds it: "In the " is two words and an
/// empty third one being typed.
public struct Typing: Hashable, Sendable {
    public let text: String
    public let start: String
    public let before: String
    public let after: String
    public let cuts: Int?
    public let firstWord: Int
    public let words: [String]

    /// The text as it is typed: its words with one space between them.
    private let spaced: String

    public init(_ text: String, start: String = "", before: String = "", after: String = "", cuts: Int? = nil, firstWord: Int = 0) {
        self.text = text
        self.start = start
        self.before = before
        self.after = after
        self.cuts = cuts
        self.firstWord = firstWord
        words = PassageText.words(text)
        spaced = words.joined(separator: " ")
    }

    /// How many characters of `typed` fit the passage from its start, forgiven as `done` forgives.
    public func fitting(_ typed: String) -> Int { min(PassageText.typedFitLength(typed, spaced), typed.utf16.count) }

    /// Whether `typed` is the whole text, lookalikes, case and ungraded punctuation forgiven.
    public func done(_ typed: String) -> Bool { PassageText.typedEquals(typed, text) }

    /// Whether the text is checked as a whole, level 5's way, instead of fitted word by word.
    public var checked: Bool { cuts != nil }

    /// `typed` cut back to the part that fits the passage, written as the passage writes it, and
    /// the passage's next letter after it; marks and spaces on the way to that letter come along.
    /// The whole text when nothing is left to add.
    public func cut(_ typed: String) -> String {
        let right = Utf16.string(Utf16.units(typed).prefix(fitting(typed)))
        let units = Utf16.units(spaced)
        // Where the right part ends in the passage: a part with nothing to compare ends at its start.
        var end = PassageText.typedEquals(right, "") ? 0 : PassageText.typedFitLength(spaced, right)
        while end < units.count && !Utf16.isLetterOrDigit(units[end]) { end += 1 }
        return Utf16.string(units.prefix(min(end + 1, units.count)))
    }

    /// The passage's word at `index` where the typed text went wrong, and the `typed` word there, if any.
    public struct WrongWord: Hashable, Sendable {
        public let index: Int
        public let typed: String?

        public init(_ index: Int, _ typed: String?) {
            self.index = index
            self.typed = typed
        }
    }

    /// Where `typed` first stops being the passage: the index of the passage's word there, at
    /// most the last word's, and the typed word that stands in its place, nil when the typed
    /// text ends before it. Words that are only ungraded marks are passed over on both sides, as
    /// the end check passes over them.
    public func wrongWord(_ typed: String) -> WrongWord {
        let given = typed.components(separatedBy: " ").filter { !PassageText.typedEquals($0, "") }
        var next = 0
        for (index, word) in words.enumerated() {
            if PassageText.typedEquals(word, "") { continue }
            guard next < given.count else { return WrongWord(index, nil) }
            if !PassageText.typedEquals(given[next], word) { return WrongWord(index, given[next]) }
            next += 1
        }
        return WrongWord(words.count - 1, next < given.count ? given[next] : nil)
    }

    /// The index of the word `typed` is in the middle of, or about to start.
    public func at(_ typed: String) -> Int { typed.components(separatedBy: " ").count - 1 }

    /// The words to take for the one being typed in `typed`: the passage's own words from its
    /// place on that start with it, each once, the likest first. None while nothing of it is
    /// typed, or once it is typed out exactly.
    public func row(_ typed: String) -> [String] {
        let partial = typed.components(separatedBy: " ").last ?? ""
        if checked || partial.isEmpty { return [] }
        let index = at(typed)
        if index < words.count && Self.typedOut(partial, words[index]) { return [] }
        var distinct: [String] = []
        for word in words.dropFirst(index) where PassageText.typedStartsWith(word, partial) && !distinct.contains(word) {
            distinct.append(word)
        }
        return PassageList.stable(distinct) { PassageText.wordSimilarity(partial, $0) > PassageText.wordSimilarity(partial, $1) }
    }

    /// Whether `word`, taken with `typed` in the field, is the word that stands there.
    public func isRight(_ typed: String, _ word: String) -> Bool {
        let index = at(typed)
        return index < words.count && PassageText.typedEquals(word, words[index])
    }

    /// `typed` with the word being typed replaced by `word` and a space after it. A right word
    /// is put in as the passage writes it; when a lone mark, a dash or a colon, stands after it,
    /// the mark comes along, so nobody hunts for it on the keyboard.
    public func take(_ typed: String, _ word: String) -> String {
        let before = Array(typed.components(separatedBy: " ").dropLast())
        let index = before.count
        if !isRight(typed, word) { return (before + [word]).joined(separator: " ") + " " }
        let next = index + 1 < words.count ? words[index + 1] : nil
        let mark = next.flatMap { Self.loneMarks.contains(PassageText.foldTypeable($0)) ? $0 : nil }
        return (before + [words[index]] + (mark.map { [$0] } ?? [])).joined(separator: " ") + " "
    }

    /// Whether `partial` is `word` letter for letter, lookalikes and case forgiven.
    private static func typedOut(_ partial: String, _ word: String) -> Bool {
        PassageText.foldTypeable(partial).utf16.count == PassageText.foldTypeable(word).utf16.count
            && PassageText.typedStartsWith(word, partial)
    }

    /// Marks a passage may hold as a word of their own, between two clauses.
    private static let loneMarks: Set<String> = ["-", ":", ";", ".", ","]
}
