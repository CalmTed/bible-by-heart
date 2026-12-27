/// How far the address picker has come: a `book`, then the `chapter` whose verses are in sight,
/// then the verses picked in it. One tap picks a verse (`start`); a tap on a later verse makes a
/// range up to it (`end`); any tap after that starts again from the verse tapped. Once a verse is
/// picked, the picker can go on into the next chapter and keep the start, so a range can end in
/// a later chapter.
public struct AddressPick: Hashable, Sendable {
    public enum Step: Sendable { case book, chapter, verse }

    /// How a verse of the chapter in sight is marked: an end of the pick, or a verse inside it.
    public enum Mark: Sendable { case unmarked, end, inside }

    /// The most verses one passage can hold.
    public static let maxVerses = 500

    public let book: Int?
    public let chapter: Int?
    public let start: Verse?
    public let end: Verse?

    public init(book: Int? = nil, chapter: Int? = nil, start: Verse? = nil, end: Verse? = nil) {
        self.book = book
        self.chapter = chapter
        self.start = start
        self.end = end
    }

    public var step: Step {
        if book == nil { return .book }
        if chapter == nil { return .chapter }
        return .verse
    }

    public func with(book: Int) -> AddressPick { AddressPick(book: book) }

    public func with(chapter: Int) -> AddressPick { AddressPick(book: book, chapter: chapter) }

    /// The pick after a tap on `verse` of the chapter in sight.
    public func tap(_ verse: Int) -> AddressPick {
        guard let chapter else { return self }
        let tapped = Verse(chapter, verse)
        guard let first = start, end == nil else { return AddressPick(book: book, chapter: chapter, start: tapped) }
        if tapped == first { return AddressPick(book: book, chapter: chapter) }
        if first < tapped { return AddressPick(book: book, chapter: chapter, start: first, end: tapped) }
        return AddressPick(book: book, chapter: chapter, start: tapped)
    }

    /// Whether the picker can go on into the next chapter of `numbering`, keeping the start.
    public func canGoOn(_ numbering: Numbering) -> Bool {
        guard let book, let chapter else { return false }
        return start != nil && chapter < numbering.chapterCount(book)
    }

    /// The next chapter in sight with the start kept and any end dropped, so the next tap ends the range there.
    public func goOn(_ numbering: Numbering) -> AddressPick {
        canGoOn(numbering) ? AddressPick(book: book, chapter: (chapter ?? 0) + 1, start: start) : self
    }

    /// One step back: from a chapter the pick went on into, to the chapter before it with the pick
    /// kept; from the verses to the chapters; from the chapters to the books. Nil from the books,
    /// where back leaves the picker.
    public func back() -> AddressPick? {
        guard let book else { return nil }
        guard let chapter else { return AddressPick() }
        if let first = start, chapter > first.chapter { return AddressPick(book: book, chapter: chapter - 1, start: start, end: end) }
        return AddressPick(book: book)
    }

    /// The picked verses as an address; nil until a verse is picked.
    public var address: Address? {
        guard let book, let start else { return nil }
        return try? Address(
            book: book, startChapter: start.chapter, startVerse: start.verse, endChapter: end?.chapter, endVerse: end?.verse)
    }

    public func mark(_ verse: Int) -> Mark {
        guard let chapter, let first = start else { return .unmarked }
        let v = Verse(chapter, verse)
        guard let last = end else { return v == first ? .end : .unmarked }
        if v == first || v == last { return .end }
        return first < v && v < last ? .inside : .unmarked
    }

    /// Whether the pick is too long to learn as one passage, counted in `numbering`: over
    /// `maxVerses`, or across chapters more than half the book.
    public func tooLong(_ numbering: Numbering) -> Bool {
        guard let address else { return false }
        let count = address.verseCount(numbering)
        let acrossChapters = address.endChapter != nil && address.endChapter != address.startChapter
        return count > Self.maxVerses || (acrossChapters && count * 2 > numbering.verseCount(address.book))
    }

    /// Whether every chapter and verse of the pick exists in `numbering`: a pick read back after
    /// the app was away is checked before it is shown.
    public func fits(_ numbering: Numbering) -> Bool {
        guard let book else { return chapter == nil && start == nil && end == nil }
        if !(0..<Address.bookCount).contains(book) { return false }
        guard let chapter else { return start == nil && end == nil }
        let exists = { (v: Verse) in v.verse >= 1 && v.verse <= numbering.lastVerse(book, v.chapter) }
        if chapter < 1 || chapter > numbering.chapterCount(book) { return false }
        guard let first = start else { return end == nil }
        return exists(first) && first.chapter <= chapter && (end.map { exists($0) && first < $0 } ?? true)
    }

    /// The pick that shows `address` picked, in sight in the chapter it ends in.
    public static func of(_ address: Address) -> AddressPick {
        let end = address.endChapter.flatMap { chapter in address.endVerse.map { Verse(chapter, $0) } }
        return AddressPick(
            book: address.book,
            chapter: end?.chapter ?? address.startChapter,
            start: Verse(address.startChapter, address.startVerse),
            end: end
        )
    }
}
