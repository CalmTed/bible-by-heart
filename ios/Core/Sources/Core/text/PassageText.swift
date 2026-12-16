import Foundation

/// A few sentences shown around a range; `truncated` means more were left out on that side.
public struct SentenceContext: Equatable, Sendable {
    public let text: String
    public let truncated: Bool

    public init(text: String, truncated: Bool) {
        self.text = text
        self.truncated = truncated
    }

    /// As read before the range: "…" after it points at the range, "…" in front where more was left out.
    public func shownBefore() -> String { (truncated ? "\(Self.ellipsis) " : "") + text + " \(Self.ellipsis)" }

    /// As read after the range: "…" in front points back at the range, "…" after it where more was left out.
    public func shownAfter() -> String { "\(Self.ellipsis) " + text + (truncated ? " \(Self.ellipsis)" : "") }

    private static let ellipsis = "…"
}

/// Everything the app knows about the text of a passage: its sentences, its words, and how what
/// the person typed is compared with it. Test generators and the screens that show a test both
/// ask here, so a stored sentence range or word index means the same text on both sides.
///
/// A sentence range is a `ClosedRange` of sentence indexes; nil means the whole passage. Every
/// position and length counts UTF-16 units, as the Android app's do.
public enum PassageText {
    /// How many words a test shows as the prompt when it shows the opening instead of the address.
    public static let firstFewWords = 4

    /// A sentence is a run of text up to and including its closing punctuation.
    private static let sentence = Pattern("[^.!?;]+[.!?;]*")

    /// Whitespace as a person sees it: also the Unicode spaces a stored text may carry.
    private static let whitespace = "[ \\t\\n\\u000B\\f\\r\\p{Z}\\uFEFF]"
    private static let whitespaceRun = Pattern("\(whitespace)+")
    private static let whitespaceRunOfTwo = Pattern("\(whitespace){2,}")

    /// What parts the words of `words`: a run of whitespace, or one plain space.
    private static let wordGap = Pattern("\(whitespace){2,}| ")

    private static let notLetterOrDigit = Pattern("[^\\p{L}\\p{N}]")

    /// Punctuation the typed comparison never grades, plus the ellipsis the 1:1 fold cannot carry.
    private static let ignoredPunctuation: Set<UInt16> = Set("-,.:;!?'\"…".utf16)
    private static let ignoredPunctuationPattern = Pattern("[-,.:;!?'\"…]")

    /// Each entry is what the keyboard produces and the characters that look exactly like it.
    /// Written as code points: half are invisible in an editor, the other half look identical on
    /// purpose. Strictly one unit for one, so folding keeps the length of the composed text
    /// and an index in the folded text is the same index in the composed one.
    ///
    /// Only Cyrillic letters identical to a Latin one in both cases are here, and no two fold
    /// onto the same Latin letter, so two different Ukrainian letters never become equal.
    private static let typingEquivalents: [(Character, String)] = [
        // hyphen, non-breaking hyphen, figure dash, en dash, em dash, horizontal bar, minus sign
        ("-", "\u{2010}\u{2011}\u{2012}\u{2013}\u{2014}\u{2015}\u{2212}"),
        // curly, low and high-reversed double quotes, guillemets, double prime
        ("\"", "\u{201C}\u{201D}\u{201E}\u{201F}\u{00AB}\u{00BB}\u{2033}"),
        // curly, low and high-reversed single quotes, prime, acute, backtick: the Ukrainian
        // apostrophe arrives as any of these
        ("'", "\u{2018}\u{2019}\u{201A}\u{201B}\u{2032}\u{00B4}`"),
        // spaces that are not the space bar: no-break, narrow no-break, thin, figure, tab
        (" ", "\u{00A0}\u{202F}\u{2009}\u{2007}\u{0009}"),
        ("a", "\u{0430}"), ("A", "\u{0410}"),
        ("c", "\u{0441}"), ("C", "\u{0421}"),
        ("e", "\u{0435}"), ("E", "\u{0415}"),
        ("i", "\u{0456}"), ("I", "\u{0406}"),
        ("o", "\u{043E}"), ("O", "\u{041E}"),
        ("p", "\u{0440}"), ("P", "\u{0420}"),
        ("x", "\u{0445}"), ("X", "\u{0425}"),
        ("y", "\u{0443}"), ("Y", "\u{0423}"),
    ]

    private static let lookalikes: [UInt16: UInt16] = {
        var map: [UInt16: UInt16] = [:]
        for (plain, lookalikes) in typingEquivalents {
            guard let target = plain.utf16.first else { continue }
            for unit in lookalikes.utf16 { map[unit] = target }
        }
        return map
    }()

    /// The sentences of `text`, closing punctuation kept, trimmed, empty ones dropped.
    public static func sentences(_ text: String) -> [String] {
        sentence.matches(in: text).compactMap { match in
            let trimmed = Utf16.string(Utf16.trimmed(Utf16.units(match.groups[0] ?? "")))
            return trimmed.isEmpty ? nil : trimmed
        }
    }

    /// Sentences joined back into readable text.
    public static func joinSentences(_ sentences: [String]) -> String { sentences.joined(separator: " ") }

    /// The text a sentence `range` points at: what the person has to recall.
    public static func rangeText(_ text: String, _ range: ClosedRange<Int>?) -> String {
        guard let range else { return text }
        return joinSentences(within(sentences(text), range.lowerBound, range.upperBound + 1))
    }

    /// The same slice for reading: "..." on each side the passage continues beyond it.
    public static func rangeDisplayText(_ text: String, _ range: ClosedRange<Int>?) -> String {
        guard let range else { return text }
        let all = sentences(text)
        let start = min(max(range.lowerBound, 0), all.count)
        let end = min(max(range.upperBound + 1, start), all.count)
        if start == end { return "" }
        let before = start == 0 ? "" : "..."
        let after = end == all.count ? "" : "..."
        return before + joinSentences(within(all, start, end)) + after
    }

    /// Up to `maxSentences` sentences before `range`; nil when nothing comes before it.
    public static func contextBefore(_ text: String, _ range: ClosedRange<Int>?, maxSentences: Int) -> SentenceContext? {
        let all = sentences(text)
        guard let range else { return nil }
        let start = min(range.lowerBound, all.count)
        if start <= 0 { return nil }
        let truncated = start > maxSentences
        let from = truncated ? start - maxSentences : 0
        return SentenceContext(text: joinSentences(within(all, from, start)), truncated: truncated)
    }

    /// Up to `maxSentences` sentences after `range`; nil when nothing comes after it.
    public static func contextAfter(_ text: String, _ range: ClosedRange<Int>?, maxSentences: Int) -> SentenceContext? {
        let all = sentences(text)
        guard let range else { return nil }
        let end = range.upperBound + 1
        if end >= all.count { return nil }
        let until = min(end + maxSentences, all.count)
        return SentenceContext(text: joinSentences(within(all, end, until)), truncated: until < all.count)
    }

    /// The items from `from` until `until`, cut to the list: a range outlives an edited text.
    private static func within(_ list: [String], _ from: Int, _ until: Int) -> [String] {
        let start = min(max(from, 0), list.count)
        return Array(list[start..<min(max(until, start), list.count)])
    }

    /// The words of `text`, as stored word indexes mean them: runs of whitespace collapse, so
    /// index N is the same word for the generator and for the screen.
    public static func words(_ text: String) -> [String] {
        let collapsed = Utf16.string(Utf16.trimmed(Utf16.units(whitespaceRunOfTwo.replacing(in: text, with: " "))))
        return collapsed.isEmpty ? [] : collapsed.components(separatedBy: " ")
    }

    /// Where each of the `words` of `text` stands in `text` itself, in UTF-16 units, so a word
    /// index marks the word as shown.
    public static func wordRanges(_ text: String) -> [Range<Int>] {
        let units = Utf16.units(text)
        var ranges: [Range<Int>] = []
        var start = 0
        func take(_ until: Int) {
            var from = start
            var to = until
            while from < to && Utf16.isWhitespace(units[from]) { from += 1 }
            while to > from && Utf16.isWhitespace(units[to - 1]) { to -= 1 }
            if from < to { ranges.append(from..<to) }
        }
        for gap in wordGap.matches(in: text) {
            take(gap.range.lowerBound)
            start = gap.range.upperBound
        }
        take(units.count)
        return ranges
    }

    /// Whether two words are the same word to read and to type: only letters and digits count,
    /// case does not. Equality of letters, not similarity: a misspelling is still a different
    /// word. Two words with no letters at all are never the same word.
    public static func sameWord(_ a: String, _ b: String) -> Bool {
        let left = lettersOf(a)
        return !left.isEmpty && Array(left.utf16) == Array(lettersOf(b).utf16)
    }

    private static func lettersOf(_ word: String) -> String { notLetterOrDigit.replacing(in: word, with: "").lowercased() }

    /// `text` composed (a letter written as base + combining mark becomes one character), then
    /// every lookalike folded to the character a keyboard has, one unit for one.
    public static func foldTypeable(_ text: String) -> String {
        Utf16.string(foldedUnits(text))
    }

    private static func foldedUnits(_ text: String) -> [UInt16] {
        text.precomposedStringWithCanonicalMapping.utf16.map { lookalikes[$0] ?? $0 }
    }

    /// The comparison form: folded, case-blind, ungraded punctuation dropped, whitespace collapsed.
    private static func typedForm(_ text: String) -> String {
        let lower = foldTypeable(text).lowercased()
        let spaced = whitespaceRun.replacing(in: ignoredPunctuationPattern.replacing(in: lower, with: ""), with: " ")
        return Utf16.string(Utf16.trimmed(Utf16.units(spaced)))
    }

    /// Whether what was typed is the passage, lookalikes, case and ungraded punctuation forgiven.
    public static func typedEquals(_ typed: String, _ target: String) -> Bool {
        Array(typedForm(typed).utf16) == Array(typedForm(target).utf16)
    }

    /// How many units of `target` were typed right from the start, lookalikes and case
    /// forgiven. Counted in the composed target, `foldTypeable`'s length.
    public static func typedPrefixLength(_ typed: String, _ target: String) -> Int {
        let foldedTyped = foldedUnits(typed)
        let foldedTarget = foldedUnits(target)
        let limit = min(foldedTyped.count, foldedTarget.count)
        var matched = 0
        while matched < limit && Utf16.lowercased(foldedTyped[matched]) == Utf16.lowercased(foldedTarget[matched]) {
            matched += 1
        }
        return matched
    }

    /// How many units of `typed` fit `target` from the start, forgiving what `typedEquals`
    /// forgives: lookalikes, case, and the ungraded punctuation, skipped on either side. Counted
    /// in `typed`, composed.
    public static func typedFitLength(_ typed: String, _ target: String) -> Int {
        let (typedForm, ends) = comparedWithEnds(typed)
        let targetForm = comparedWithEnds(target).form
        var matched = 0
        while matched < typedForm.count && matched < targetForm.count && typedForm[matched] == targetForm[matched] { matched += 1 }
        if matched == typedForm.count { return typed.utf16.count }
        if matched == 0 { return 0 }
        return ends[matched - 1]
    }

    /// `text` in the comparison form, built one unit at a time, and for each of its units
    /// where in the composed `text` the unit it came from ends.
    private static func comparedWithEnds(_ text: String) -> (form: [UInt16], ends: [Int]) {
        var form: [UInt16] = []
        var ends: [Int] = []
        for (index, character) in foldedUnits(text).enumerated() {
            if ignoredPunctuation.contains(character) { continue }
            if Utf16.isSpace(character) {
                if let last = form.last, last != 0x20 {
                    form.append(0x20)
                    ends.append(index + 1)
                }
            } else {
                form.append(Utf16.lowercased(character))
                ends.append(index + 1)
            }
        }
        return (form, ends)
    }

    /// Whether `target` begins with everything `typed` so far, forgiving as `typedPrefixLength`.
    public static func typedStartsWith(_ target: String, _ typed: String) -> Bool {
        typedPrefixLength(typed, target) == foldedUnits(typed).count
    }

    /// How alike two words look, above 0 and up to 1: half from the distinct units they
    /// share against the longer one's length, half from how close their lengths are. Case and
    /// punctuation count. Equal words are 1, and so are two different words of the same letters.
    public static func wordSimilarity(_ a: String, _ b: String) -> Double {
        let left = Utf16.units(a)
        let right = Utf16.units(b)
        if left == right { return 1.0 }
        let longer = Double(max(left.count, right.count))
        let shared = Set(left).intersection(Set(right)).count
        return 0.5 * Double(shared) / longer + 0.5 * (1 - Double(abs(left.count - right.count)) / longer)
    }

    /// The opening `count` words, trailing space kept: the person types on from there.
    public static func firstWords(_ text: String, count: Int = PassageText.firstFewWords) -> String {
        text.components(separatedBy: " ").prefix(count).joined(separator: " ") + " "
    }
}
