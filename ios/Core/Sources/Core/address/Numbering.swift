/// The chapters and verses one translation has. Translations number their own chapters and
/// disagree everywhere (Joel has three chapters or four, Daniel 3 runs to 30 verses or 100), so
/// every question about where a chapter ends is asked of the numbering of the translation the
/// address is written in.
///
/// A chapter holds its highest verse number rather than a count of verses: a translation that
/// leaves a verse out still numbers around the gap, and the last verse stays reachable.
public final class Numbering: Sendable {
    private let books: [[Int]]

    private init(books: [[Int]]) { self.books = books }

    /// How many chapters the book has; 0 for a book outside the 66.
    public func chapterCount(_ book: Int) -> Int { books.indices.contains(book) ? books[book].count : 0 }

    /// The highest verse number of a chapter (counted from 1), and 0 for a chapter this
    /// translation does not have: one answer for a picker that draws no verse and a reference
    /// that is refused.
    public func lastVerse(_ book: Int, _ chapter: Int) -> Int {
        guard books.indices.contains(book), books[book].indices.contains(chapter - 1) else { return 0 }
        return books[book][chapter - 1]
    }

    /// How many verses the book has, as the sum of its chapters' highest verse numbers.
    public func verseCount(_ book: Int) -> Int { books.indices.contains(book) ? books[book].reduce(0, +) : 0 }

    /// The KJV table. It answers for every translation with no numbering of its own: one the
    /// person named, ESV (which numbers its verses as the KJV does), and a reference read
    /// before any translation is chosen.
    public static let kjv = decode(NumberingTables.kjv)

    private static let shipped: [String: Numbering] = NumberingTables.byTranslationId.mapValues(decode)

    /// The numbering of the translation with this id, and the KJV table when it has none.
    public static func of(_ translationId: String?) -> Numbering {
        translationId.flatMap { shipped[$0] } ?? kjv
    }

    private static func decode(_ table: String) -> Numbering {
        Numbering(
            books: table.split(separator: ";").map { book in
                book.split(separator: ",").map { verse in
                    guard let last = Int(verse) else { preconditionFailure("a numbering table holds \(verse)") }
                    return last
                }
            })
    }
}
