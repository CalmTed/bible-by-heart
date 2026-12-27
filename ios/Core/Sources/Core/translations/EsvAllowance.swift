/// How much ESV text the device may keep: at most `maxVerses` verses in all and at most half the
/// verses of any one book, the limit Crossway's terms set for keeping its text. A verse is counted
/// once however many kept addresses share it. ESV numbers its verses as the KJV does.
public enum EsvAllowance {
    public static let maxVerses = 500

    public enum Plan: Equatable, Sendable {
        /// Keep the text, after dropping the kept text of `drop`.
        case keep(drop: [Address])

        /// The text does not fit: it is not kept, and is fetched each time it is needed.
        case skip
    }

    /// Whether the text of `address` may join the text kept for `kept`. When it does not fit, room
    /// is made by dropping `droppable` addresses, in their order, taking only those that bring the
    /// overflow down; if even all of them cannot make room, nothing is dropped.
    public static func plan(kept: [Address], droppable: [Address], address: Address) -> Plan {
        var remaining = kept.filter { $0 != address }
        var dropped: [Address] = []
        for candidate in droppable {
            if overflow(remaining, address) == 0 { break }
            guard remaining.contains(candidate) else { continue }
            let without = remaining.filter { $0 != candidate }
            if overflow(without, address) < overflow(remaining, address) {
                remaining = without
                dropped.append(candidate)
            }
        }
        if overflow(remaining, address) > 0 { return .skip }
        // A later, larger drop can make an earlier one needless: it goes back while the text still fits.
        for candidate in dropped.reversed() where overflow(remaining + [candidate], address) == 0 {
            remaining.append(candidate)
            dropped.removeAll { $0 == candidate }
        }
        return .keep(drop: dropped)
    }

    /// By how many verses keeping `address` beside `kept` goes past the limit, in all and in its book.
    private static func overflow(_ kept: [Address], _ address: Address) -> Int {
        let all = verses(kept + [address])
        let inBook = all.filter { $0.book == address.book }.count
        let bookLimit = Numbering.kjv.verseCount(address.book) / 2
        return max(0, all.count - maxVerses) + max(0, inBook - bookLimit)
    }

    private static func verses(_ addresses: [Address]) -> Set<BookVerse> {
        Set(
            addresses.flatMap { address in
                address.verses(Numbering.kjv).map { BookVerse(book: address.book, chapter: $0.chapter, verse: $0.verse) }
            })
    }

    private struct BookVerse: Hashable {
        let book: Int
        let chapter: Int
        let verse: Int
    }
}
