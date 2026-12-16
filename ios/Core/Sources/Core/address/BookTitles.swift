/// What the 66 books are called, long and short, in every language book names are given in.
/// These are scripture data, not interface text: an address takes the language of its
/// translation, so a Russian address reads in Russian inside an English or Ukrainian interface.
public enum BookTitles {
    /// The full title, as an address is written with it: "Genesis", "Буття".
    public static func long(_ book: Int, _ language: BookNameLanguage) -> String { titles(language)[book].0 }

    /// The abbreviation, as a list of books shows it: "Gen", "Бут". A language with no
    /// abbreviation of its own for a book shows the English one.
    public static func short(_ book: Int, _ language: BookNameLanguage) -> String {
        titles(language)[book].1 ?? english[book].1 ?? english[book].0
    }

    /// Every spelling an address in `language` is read with: the full title, the language's own
    /// abbreviation (never the English one `short` shows in its place) and the `BookAliases`.
    public static func spellings(_ book: Int, _ language: BookNameLanguage) -> [String] {
        let (long, short) = titles(language)[book]
        var spellings: [String] = []
        for spelling in [long] + [short].compactMap({ $0 }) + BookAliases.of(book, language) where !spellings.contains(spelling) {
            spellings.append(spelling)
        }
        return spellings
    }

    private static func titles(_ language: BookNameLanguage) -> [(String, String?)] {
        switch language {
        case .english: english
        case .ukrainian: ukrainian
        case .russian: russian
        }
    }
}
