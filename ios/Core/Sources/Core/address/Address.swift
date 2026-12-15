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
        case let (a?, b?): a < b
        }
    }

    public var description: String {
        let start = "\(book) \(startChapter):\(startVerse)"
        guard let endChapter, let endVerse else { return start }
        return "\(start)-\(endChapter):\(endVerse)"
    }
}
