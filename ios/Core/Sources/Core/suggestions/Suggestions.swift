import Foundation

/// The curated dataset behind the passage suggestions: which passages people learn, how popular
/// each is among people reading in a language, what each speaks about, and which passages are
/// learned together. bbh-api serves it; the app ships one too, so suggestions work offline (see
/// `SuggestionList`).
public final class Suggestions: Sendable {
    /// The shipped dataset's file name among the app's resources.
    public static let fileName = "suggestions.json"

    /// Every topic, in the order they are shown; one may have no passages.
    public let themes: [SuggestionTheme]
    public let passages: [SuggestedPassage]
    private let popular: [BookNameLanguage: [SuggestedPassage]]
    private let together: [String: [SuggestedPassage]]

    private init(
        _ themes: [SuggestionTheme],
        _ passages: [SuggestedPassage],
        _ popular: [BookNameLanguage: [SuggestedPassage]],
        _ together: [String: [SuggestedPassage]]
    ) {
        self.themes = themes
        self.passages = passages
        self.popular = popular
        self.together = together
    }

    /// The passages suggested to people reading in `language`, most popular first. A translation
    /// may lack some of them: the caller skips those whose `SuggestedPassage.addressIn` is nil.
    public func popular(_ language: BookNameLanguage) -> [SuggestedPassage] { popular[language] ?? [] }

    /// The passages learned together with `passage`. A link counts from both sides; the list is in
    /// the order the links are written in the file, whichever passage they are written on.
    public func learnedWith(_ passage: SuggestedPassage) -> [SuggestedPassage] { together[passage.id] ?? [] }

    /// The dataset the app ships, from its file at `url`. It reads a file: run it on the task executor.
    public static func load(_ url: URL) throws -> Suggestions {
        try read(try String(contentsOf: url, encoding: .utf8))
    }

    /// Reads the dataset from its JSON `text`. The dataset is checked whole: an unknown theme or
    /// passage, a theme with no name, a verse its numbering does not have, or a passage or theme
    /// listed twice is refused with a `StoredDataError`, never skipped.
    ///
    /// A passage's `theme` is one the apps that shipped with a fixed set of them know; where its
    /// own is another, `topic` names it.
    public static func read(_ text: String) throws -> Suggestions {
        let root = try Json.decode(text).asObject()
        let themes = try root.required("topics").asArray().map { try theme(try $0.asObject()) }
        var themeByCode: [String: SuggestionTheme] = [:]
        for theme in themes { themeByCode[theme.code] = theme }
        if themeByCode.count != themes.count { throw fail("a theme is listed twice") }
        let rows = try root.required("passages").asArray().map { try $0.asObject() }
        let passages = try rows.map { try passage($0, themeByCode) }
        var byId: [String: SuggestedPassage] = [:]
        for passage in passages { byId[passage.id] = passage }
        if byId.count != passages.count { throw fail("a passage id is listed twice") }
        func listed(_ id: String, _ at: String) throws -> SuggestedPassage {
            guard let passage = byId[id] else { throw fail("\(at): no passage '\(id)'") }
            return passage
        }

        var links: [String: [String]] = [:]
        func link(_ from: String, _ to: String) {
            if !(links[from] ?? []).contains(to) { links[from, default: []].append(to) }
        }
        for row in rows {
            let id = try row.required("id").asString()
            for linked in try row["with"]?.asArray() ?? [] {
                let other = try listed(try linked.asString(), id).id
                if other == id { throw fail("\(id): linked with itself") }
                link(id, other)
                link(other, id)
            }
        }

        var popular: [BookNameLanguage: [SuggestedPassage]] = [:]
        for (code, ids) in try root.required("popular").asObject().members {
            guard let language = BookNameLanguage.of(code) else { throw fail("no language '\(code)'") }
            let list = try ids.asArray().map { try listed(try $0.asString(), "popular \(code)") }
            if Set(list.map(\.id)).count != list.count { throw fail("popular \(code): a passage is listed twice") }
            popular[language] = list
        }
        return Suggestions(themes, passages, popular, links.mapValues { ids in ids.compactMap { byId[$0] } })
    }

    private static func theme(_ row: JsonObject) throws -> SuggestionTheme {
        let code = try row.required("code").asString()
        func name(_ language: String) throws -> String {
            let name = try row.required(language).asString()
            if name.allSatisfy(\.isWhitespace) { throw fail("theme '\(code)' has no name") }
            return name
        }
        return SuggestionTheme(code: code, english: try name("en"), ukrainian: try name("uk"))
    }

    private static func passage(_ row: JsonObject, _ themes: [String: SuggestionTheme]) throws -> SuggestedPassage {
        let id = try row.required("id").asString()
        let themeCode = try (row["topic"] ?? row.required("theme")).asString()
        let fallback = try row.required("address").asString()
        let overrides = try row["in"]?.asObject() ?? JsonObject()
        if let unknown = overrides.keys.first(where: { !otherNumberings.contains($0) }) {
            throw fail("\(id): no numbering '\(unknown)'")
        }
        guard let theme = themes[themeCode] else { throw fail("\(id): no theme '\(themeCode)'") }
        var addresses: [String: Address] = [:]
        for numbering in [SuggestedPassage.kjvNumbering] + otherNumberings.sorted() {
            let written = try overrides[numbering].map { try $0.asStringOrNil() } ?? fallback
            if let written { addresses[numbering] = try address(written, numbering, id) }
        }
        return SuggestedPassage(id: id, theme: theme, addresses: addresses)
    }

    /// The numberings besides the KJV's that the dataset gives addresses in: every one the app
    /// ships, so no translation's picker is left without passages.
    private static let otherNumberings = Set(NumberingTables.byTranslationId.keys)

    /// "John 3:16", "John 3:16-18" or "John 3:16-4:2", with the book's English title.
    private static let addressPattern = Pattern("^(.+) ([0-9]+):([0-9]+)(?:-(?:([0-9]+):)?([0-9]+))?\\z")

    private static let bookByTitle: [String: Int] = Dictionary(
        (0..<Address.bookCount).map { (BookTitles.long($0, .english), $0) },
        uniquingKeysWith: { first, _ in first }
    )

    private static func address(_ text: String, _ numbering: String, _ id: String) throws -> Address {
        guard let match = addressPattern.matches(in: text).first,
            let title = match.groups[1], let startChapter = match.groups[2].flatMap({ Int($0) }),
            let startVerse = match.groups[3].flatMap({ Int($0) })
        else {
            throw fail("\(id): unreadable address '\(text)'")
        }
        guard let book = bookByTitle[title] else { throw fail("\(id): no book '\(title)'") }
        let endVerse = match.groups[5].flatMap { Int($0) }
        let endChapter = endVerse == nil ? nil : (match.groups[4].flatMap { Int($0) } ?? startChapter)
        let address: Address
        do {
            address = try Address(
                book: book, startChapter: startChapter, startVerse: startVerse, endChapter: endChapter, endVerse: endVerse)
        } catch {
            throw fail("\(id): '\(text)': \(error)")
        }
        let verses = Numbering.of(numbering)
        let endsInside = verses.lastVerse(book, address.endChapter ?? address.startChapter) >= (address.endVerse ?? address.startVerse)
        if verses.lastVerse(book, address.startChapter) < address.startVerse || !endsInside {
            throw fail("\(id): '\(text)' is not in the \(numbering) numbering")
        }
        return address
    }

    private static func fail(_ reason: String) -> StoredDataError { StoredDataError("suggestions: \(reason)") }
}
