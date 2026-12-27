/// A place in a translation: a book of the 66 (0 is Genesis, 65 is Revelation), a start verse
/// and, for a range, an end verse. A single verse has no end. Chapters and verses count from 1,
/// as people write them, in the numbering of the translation the address belongs to.
///
/// A verse range has exactly one spelling (a single verse never carries an end equal to its
/// start), so two addresses name the same verses exactly when they are equal.
///
/// Addresses sort in Bible order: book, chapter, verse, and a single verse before the ranges
/// that start on it.
public struct Address: Hashable, Sendable, Comparable, CustomStringConvertible {
    public static let bookCount = 66
    private static let noEnd = -1
    private static let chapterStep = 1000

    public let book: Int
    public let startChapter: Int
    public let startVerse: Int
    public let endChapter: Int?
    public let endVerse: Int?

    public init(book: Int, startChapter: Int, startVerse: Int, endChapter: Int? = nil, endVerse: Int? = nil) throws(InvalidValue) {
        guard (0..<Self.bookCount).contains(book) else { throw InvalidValue("no book \(book)") }
        guard startChapter >= 1, startVerse >= 1 else { throw InvalidValue("chapters and verses count from 1") }
        guard (endChapter == nil) == (endVerse == nil) else { throw InvalidValue("an end is a chapter and a verse") }
        if let endChapter, let endVerse {
            guard endChapter > startChapter || (endChapter == startChapter && endVerse > startVerse) else {
                throw InvalidValue("a range ends after it starts")
            }
        }
        self.init(checked: book, startChapter, startVerse, endChapter, endVerse)
    }

    /// For values already known to make an address.
    private init(checked book: Int, _ startChapter: Int, _ startVerse: Int, _ endChapter: Int?, _ endVerse: Int?) {
        self.book = book
        self.startChapter = startChapter
        self.startVerse = startVerse
        self.endChapter = endChapter
        self.endVerse = endVerse
    }

    public static func < (lhs: Address, rhs: Address) -> Bool {
        if lhs.book != rhs.book { return lhs.book < rhs.book }
        if lhs.startChapter != rhs.startChapter { return lhs.startChapter < rhs.startChapter }
        if lhs.startVerse != rhs.startVerse { return lhs.startVerse < rhs.startVerse }
        if lhs.endChapter != rhs.endChapter { return nilFirst(lhs.endChapter, rhs.endChapter) }
        return nilFirst(lhs.endVerse, rhs.endVerse)
    }

    /// Whether `a` sorts before `b`, an absent end before any end.
    private static func nilFirst(_ a: Int?, _ b: Int?) -> Bool {
        switch (a, b) {
        case (nil, nil): false
        case (nil, _): true
        case (_, nil): false
        case (let a?, let b?): a < b
        }
    }

    public var description: String {
        let start = "\(book) \(startChapter):\(startVerse)"
        guard let endChapter, let endVerse else { return start }
        return "\(start)-\(endChapter):\(endVerse)"
    }

    /// How far apart the starts of two addresses are: a book outweighs a chapter, a chapter
    /// outweighs a verse. 0 means both start on the same verse.
    public func distance(to other: Address) -> Int {
        abs(other.book - book) * 100 + abs(other.startChapter - startChapter) * 10 + abs(other.startVerse - startVerse)
    }

    /// How many verses the address spans, in the `numbering` of the translation it is written in:
    /// a span crossing a chapter has to know where that chapter ends.
    public func verseCount(_ numbering: Numbering) -> Int {
        guard let endChapter, let endVerse else { return 1 }
        if endChapter == startChapter { return endVerse - startVerse + 1 }
        let restOfStartChapter = numbering.lastVerse(book, startChapter) - startVerse + 1
        let chaptersBetween = (startChapter + 1..<max(startChapter + 1, endChapter)).reduce(0) { $0 + numbering.lastVerse(book, $1) }
        return restOfStartChapter + chaptersBetween + endVerse
    }

    /// Every verse the address spans, in order, in `numbering`.
    public func verses(_ numbering: Numbering) -> [Verse] {
        guard let endChapter, let endVerse else { return [Verse(startChapter, startVerse)] }
        return (startChapter...endChapter).flatMap { chapter -> [Verse] in
            let first = chapter == startChapter ? startVerse : 1
            let last = chapter == endChapter ? endVerse : numbering.lastVerse(book, chapter)
            return first <= last ? (first...last).map { Verse(chapter, $0) } : []
        }
    }

    /// Whether the two addresses, in the same numbering, name at least one verse in common.
    public func sharesVerse(with other: Address) -> Bool {
        book == other.book && startKey <= other.endKey && other.startKey <= endKey
    }

    /// Whether one of the two addresses starts on the verse right after the other ends, in the
    /// `numbering` both are written in; the first verse of a chapter follows the last of the one before.
    public func isNext(to other: Address, _ numbering: Numbering) -> Bool {
        startsAfter(other, numbering) || other.startsAfter(self, numbering)
    }

    /// The address from the first verse of either of the two to the last verse of either.
    public func span(with other: Address) -> Address {
        let first = startKey <= other.startKey ? self : other
        let last = endKey >= other.endKey ? self : other
        let chapter = last.endChapter ?? last.startChapter
        let verse = last.endVerse ?? last.startVerse
        let single = chapter == first.startChapter && verse == first.startVerse
        return Address(checked: book, first.startChapter, first.startVerse, single ? nil : chapter, single ? nil : verse)
    }

    private func startsAfter(_ other: Address, _ numbering: Numbering) -> Bool {
        if book != other.book { return false }
        let chapter = other.endChapter ?? other.startChapter
        let verse = other.endVerse ?? other.startVerse
        let chapterEnds = verse >= numbering.lastVerse(book, chapter)
        return chapterEnds ? startChapter == chapter + 1 && startVerse == 1 : startChapter == chapter && startVerse == verse + 1
    }

    /// A verse as one number that sorts in order: chapters count in steps of 1000 verses.
    private var startKey: Int { startChapter * Self.chapterStep + startVerse }

    private var endKey: Int { (endChapter ?? startChapter) * Self.chapterStep + (endVerse ?? startVerse) }

    /// The address as people write it, with the book's full title in `language`: "John 3:16",
    /// "John 3:16-18" within a chapter, "John 3:16-4:2" across chapters.
    public func format(_ language: BookNameLanguage) -> String {
        let start = "\(BookTitles.long(book, language)) \(startChapter):\(startVerse)"
        guard let endChapter, let endVerse else { return start }
        return endChapter == startChapter ? "\(start)-\(endVerse)" : "\(start)-\(endChapter):\(endVerse)"
    }

    /// The address as five numbers, for saved state: book, start chapter and verse, end chapter and verse or -1 for none.
    public func numbers() -> [Int] { [book, startChapter, startVerse, endChapter ?? Self.noEnd, endVerse ?? Self.noEnd] }

    /// The address `numbers` wrote; nil when `numbers` do not make one.
    public static func of(numbers: [Int]?) -> Address? {
        guard let numbers, numbers.count == 5 else { return nil }
        return try? Address(
            book: numbers[0], startChapter: numbers[1], startVerse: numbers[2],
            endChapter: numbers[3] == noEnd ? nil : numbers[3], endVerse: numbers[4] == noEnd ? nil : numbers[4]
        )
    }

    /// Reads an address out of any text: a reference typed by hand, or one shared after a
    /// quote ("For God so loved… John 3:16 ESV"). The book may be named in any language by any
    /// of its `BookTitles.spellings`, in any case, with the dot an abbreviation is written with;
    /// the verses must exist in `numbering`, the numbering of the translation the reference
    /// is read for. Nil when the text holds no such address.
    ///
    /// When several spellings match ("John" inside "1 John"), the longest one wins.
    public static func parse(_ text: String, _ numbering: Numbering) -> ParsedAddress? {
        var best: (matcher: SpellingMatcher, match: Pattern.Match)?
        for matcher in spellingMatchers {
            guard let match = matcher.firstIn(text) else { continue }
            if best == nil || matcher.spellingLength > (best?.matcher.spellingLength ?? 0) { best = (matcher, match) }
        }
        guard let best, let group = best.match.groups[1], let reference = best.match.groups[0] else { return nil }
        let numbers = group.unicodeScalars.filter { $0 == ":" || $0 == "-" || (0x30...0x39).contains($0.value) }
        let parts = String(String.UnicodeScalarView(numbers)).split(separator: "-", omittingEmptySubsequences: false)
        let start = parts[0].split(separator: ":").compactMap { Int($0) }
        guard start.count == 2 else { return nil }
        let end = parts.count > 1 ? parts[1].split(separator: ":").compactMap { Int($0) } : nil
        let (startChapter, startVerse) = (start[0], start[1])
        let (endChapter, endVerse) =
            switch end {
            case nil: (startChapter, startVerse)
            case let end? where end.count == 1: (startChapter, end[0])
            case let end?: (end[0], end[1])
            }
        let book = best.matcher.book
        let exists =
            startVerse >= 1 && endVerse >= 1 && numbering.lastVerse(book, startChapter) >= startVerse
            && numbering.lastVerse(book, endChapter) >= endVerse
        let ordered = endChapter > startChapter || (endChapter == startChapter && endVerse >= startVerse)
        guard exists, ordered else { return nil }
        let single = endChapter == startChapter && endVerse == startVerse
        guard
            let address = try? Address(
                book: book, startChapter: startChapter, startVerse: startVerse,
                endChapter: single ? nil : endChapter, endVerse: single ? nil : endVerse
            )
        else { return nil }
        return ParsedAddress(address: address, language: best.matcher.language, reference: reference)
    }

    /// chapter:verse, a range within a chapter, or a range across chapters, longest form first
    /// so a range wins over its first verse. The whitespace before it is the set JavaScript's
    /// `\s` matches, so a reference shared with a no-break space still reads.
    private static let numbersPattern =
        "([\(jsSpaceCharacters)]?"
        + "(?:[0-9]{1,3}:[0-9]{1,3}-[0-9]{1,3}:[0-9]{1,3}|[0-9]{1,3}:[0-9]{1,3}-[0-9]{1,3}|[0-9]{1,3}:[0-9]{1,3}))"

    /// Built on the first parse: several hundred patterns that a start without one never needs.
    private static let spellingMatchers: [SpellingMatcher] = BookNameLanguage.allCases.flatMap { language in
        (0..<bookCount).flatMap { book in
            BookTitles.spellings(book, language).map { SpellingMatcher(book: book, language: language, spelling: $0) }
        }
    }

    /// One spelling of a book followed by the numbers. The dot belongs to the spelling (an
    /// abbreviation is written with one, "Jn. 3:16"), so it is cut out of a shared verse with the
    /// reference.
    private struct SpellingMatcher: Sendable {
        let book: Int
        let language: BookNameLanguage
        let spellingLength: Int
        private let pattern: Pattern

        init(book: Int, language: BookNameLanguage, spelling: String) {
            self.book = book
            self.language = language
            spellingLength = spelling.utf16.count
            pattern = Pattern(Pattern.escaped(spelling) + "\\.?" + Address.numbersPattern, ignoringCase: true)
        }

        /// The first match that starts a word, so "Gen" never matches inside "regenerate".
        func firstIn(_ text: String) -> Pattern.Match? {
            let units = Utf16.units(text)
            return pattern.matches(in: text).first { match in
                match.range.lowerBound == 0 || !Utf16.isLetterOrDigit(units[match.range.lowerBound - 1])
            }
        }
    }
}
