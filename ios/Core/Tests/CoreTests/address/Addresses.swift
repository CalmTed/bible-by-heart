import Core

/// An address for a test, written as the Kotlin tests write theirs.
func addr(_ book: Int, _ startChapter: Int, _ startVerse: Int, _ endChapter: Int? = nil, _ endVerse: Int? = nil) throws -> Address {
    try Address(book: book, startChapter: startChapter, startVerse: startVerse, endChapter: endChapter, endVerse: endVerse)
}
