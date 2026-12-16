/// One verse, as (chapter, verse), counted from 1.
public struct Verse: Hashable, Sendable, Comparable, CustomStringConvertible {
    public let chapter: Int
    public let verse: Int

    public init(_ chapter: Int, _ verse: Int) {
        self.chapter = chapter
        self.verse = verse
    }

    public static func < (lhs: Verse, rhs: Verse) -> Bool {
        lhs.chapter < rhs.chapter || (lhs.chapter == rhs.chapter && lhs.verse < rhs.verse)
    }

    public var description: String { "\(chapter):\(verse)" }
}
