/// Further spellings of the books that an address is read with, beside the long and short titles
/// of `BookTitles`: the abbreviations other apps share ("Mt", "Jn", "Psalms") and the titles the
/// Ukrainian translations use themselves (Іоана, Йоана, Kulish's spellings). A bundled table, so a
/// shared reference is recognized with no network.
///
/// No spelling names two books in any language, and none repeats a title `BookTitles` already
/// gives. Russian has none of its own.
enum BookAliases {
    /// The further spellings of `book` in `language`.
    static func of(_ book: Int, _ language: BookNameLanguage) -> [String] {
        switch language {
        case .english: english[book]
        case .ukrainian: ukrainian[book]
        case .russian: []
        }
    }
}
