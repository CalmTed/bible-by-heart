import Foundation

/// Level 3's missing pieces: the passage's `words` and the first word index of each `missing`
/// piece in the bank's order. A piece is one word, or, where `ends` gives the index it stops
/// before, a phrase from its first word. They are put back in the order they stand in the
/// passage, one gap after another.
public struct Gaps: Hashable, Sendable {
    public let words: [String]
    public let missing: [Int]
    public let ends: [Int: Int]

    /// The missing pieces in the order they are put back: by their place in the passage.
    public let order: [Int]

    private let gapOfWord: [Int: Int]

    public init(_ words: [String], missing: [Int], ends: [Int: Int] = [:]) {
        self.words = words
        self.missing = missing
        self.ends = ends
        order = missing.sorted()
        var gapOfWord: [Int: Int] = [:]
        for (gap, first) in order.enumerated() {
            for word in Self.span(first, ends, words.count) { gapOfWord[word] = gap }
        }
        self.gapOfWord = gapOfWord
    }

    public var count: Int { missing.count }

    /// The word indexes of the piece that starts at `first`.
    public func span(_ first: Int) -> Range<Int> { Self.span(first, ends, words.count) }

    private static func span(_ first: Int, _ ends: [Int: Int], _ wordCount: Int) -> Range<Int> {
        first..<max(first, min(ends[first] ?? (first + 1), wordCount))
    }

    /// The piece that starts at `first`, as it reads.
    public func text(_ first: Int) -> String { span(first).map { words[$0] }.joined(separator: " ") }

    /// Which gap of `order` the word at `index` stands in; nil for a word that is not missing.
    public func gapOf(_ index: Int) -> Int? { gapOfWord[index] }

    /// Whether the bank's piece `word` fits gap number `gap` of `order`: it is that piece, or one
    /// that reads the same standing elsewhere, as two banked "and"s are one word to read.
    public func fits(_ gap: Int, _ word: Int) -> Bool {
        guard order.indices.contains(gap) else { return false }
        let wanted = order[gap]
        if word == wanted { return true }
        let given = span(word).map { words[$0] }
        let right = span(wanted).map { words[$0] }
        return given.count == right.count && zip(given, right).allSatisfy { PassageText.sameWord($0, $1) }
    }

    /// The bank's pieces not yet `used`, in the bank's order.
    public func bank(_ used: [Int]) -> [Int] { missing.filter { !used.contains($0) } }

    /// Level 3's "in order" kind: `words` with the phrases starting at `firsts` (in the bank's
    /// order) missing, the last of them reaching to `end`.
    public static func ofPhrases(_ words: [String], firsts: [Int], end: Int) -> Gaps {
        let sorted = firsts.sorted()
        var ends: [Int: Int] = [:]
        for (first, next) in zip(sorted, sorted.dropFirst()) { ends[first] = next }
        if let last = sorted.last { ends[last] = end }
        return Gaps(words, missing: firsts, ends: ends)
    }

    /// `items` in the bank's order: alphabetical by their `text` in the phone's language, the
    /// way a collator orders words; equal ones keep their order.
    static func inBankOrder<T>(_ items: [T], by text: (T) -> String) -> [T] {
        PassageList.stable(items) { text($0).compare(text($1), locale: Locale.current) == .orderedAscending }
    }
}
