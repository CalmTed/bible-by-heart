/// A suggested passage's `text` in a translation, and the `part` of it people remember it by (`so
/// loved the world`, not always its first words): a run of whole words of the text, or nil.
public struct SuggestionText: Equatable, Sendable {
    public let text: String
    public let part: String?

    public init(text: String, part: String?) {
        self.text = text
        self.part = part
    }

    /// A `text` with no remembered part written for it, as it is learned.
    public static func plain(_ text: String) -> SuggestionText { SuggestionText(text: textToLearn(text), part: nil) }
}

/// A suggested passage asked for in a translation, at its `address` there.
public struct SuggestionKey: Hashable, Sendable {
    public let translationId: String
    public let passageId: String
    public let address: Address

    public init(translationId: String, passageId: String, address: Address) {
        self.translationId = translationId
        self.passageId = passageId
        self.address = address
    }
}

/// The suggested passages' text, served by bbh-api from its bundle in every translation it has a
/// file of (not the ESV, whose passages are fetched address by address), many passages a request.
/// The text is what bbh-api serves for the same address, as `textToLearn` leaves it. The call
/// blocks: run it on the task executor, never on the main thread.
///
/// A character outside its language's `Typeable` whitelist is reported through `report`, as for
/// any fetched text, and the text handed on with it.
public final class SuggestionTexts: Sendable {
    /// The most passages one request asks for, as bbh-api takes them.
    public static let maxIds = 40
    private static let notFoundStatus = 404

    public enum Fetched: Equatable, Sendable {
        case found(SuggestionText)

        /// No text there, or no bundle in that translation.
        case notFound

        /// No text for now: offline, the server refused or answered unreadably. For the log.
        case unavailable(String)
    }

    private let api: ApiClient
    private let report: @Sendable (String) -> Void

    public init(api: ApiClient, report: @escaping @Sendable (String) -> Void = { print("SuggestionTexts: \($0)") }) {
        self.api = api
        self.report = report
    }

    /// The text of each of `passageIds` in `translationId`: found, not found, or unavailable for now.
    public func fetch(_ translationId: String, _ passageIds: [String]) -> [String: Fetched] {
        var seen = Set<String>()
        let ids = passageIds.filter { seen.insert($0).inserted }
        var fetched: [String: Fetched] = [:]
        for start in stride(from: 0, to: ids.count, by: Self.maxIds) {
            let some = Array(ids[start..<min(start + Self.maxIds, ids.count)])
            fetched.merge(fetchSome(translationId, some)) { _, new in new }
        }
        return fetched
    }

    private func fetchSome(_ translationId: String, _ ids: [String]) -> [String: Fetched] {
        let query = [("translationId", translationId), ("ids", ids.joined(separator: ","))]
        let failure: Fetched
        switch api.call(.get, .suggestionTexts, query: query) {
        case .ok(let body):
            do {
                let found = try Self.read(body, report)
                return Dictionary(uniqueKeysWithValues: ids.map { id in (id, found[id].map(Fetched.found) ?? .notFound) })
            } catch let error as StoredDataError {
                failure = .unavailable("the suggestion texts answer is not the API's: \(error)")
            } catch {
                failure = .unavailable("the suggestion texts answer is not JSON")
            }
        case .refused(let status, let message):
            failure = status == Self.notFoundStatus ? .notFound : .unavailable("refused \(status): \(message)")
        case .noAnswer(let reason):
            failure = .unavailable(reason)
        case .incompatible(let serverVersion):
            failure = .unavailable("incompatible server \(serverVersion)")
        }
        return Dictionary(uniqueKeysWithValues: ids.map { ($0, failure) })
    }

    /// Reads the API's answer `body`: by passage id, its `text` and `part`. A part that is not a
    /// run of whole words of its text is left out, never shown. Untypeable characters are
    /// reported through `report`.
    public static func read(_ body: String, _ report: (String) -> Void = { _ in }) throws -> [String: SuggestionText] {
        let answer = try Json.decode(body).asObject()
        let translationId = try answer.required("translationId").asString()
        let languageCode = try answer.required("language").asString()
        let language = BookNameLanguage.of(languageCode)
        if language == nil {
            report("Suggestion texts in \(translationId) not checked: language \(languageCode) has no typeable whitelist")
        }
        var texts: [String: SuggestionText] = [:]
        for (id, entry) in try answer.required("texts").asObject().members {
            let fields = try entry.asObject()
            let text = textToLearn(try fields.required("text").asString())
            if text.allSatisfy(\.isWhitespace) { throw StoredDataError("\(translationId) \(id): blank text") }
            if let language {
                let untypeable = Typeable.untypeable(text, language)
                if !untypeable.isEmpty {
                    report("Untypeable characters in \(translationId) \(id): \(untypeable.map(Typeable.describe).joined(separator: ", "))")
                }
            }
            let part = try fields["part"]?.asStringOrNil()
            let whole = part.map { isWordsOf($0, text) } ?? false
            if let part, !whole { report("\(translationId) \(id): '\(part)' is not whole words of its text") }
            texts[id] = SuggestionText(text: text, part: whole ? part : nil)
        }
        return texts
    }

    /// Whether `words` begin and end with a letter and stand in `text` with nothing of a word
    /// touching either end. An apostrophe belongs to its word (`LORD's`, `м'ясо`).
    static func isWordsOf(_ words: String, _ text: String) -> Bool {
        let part = Utf16.units(words)
        let units = Utf16.units(text)
        guard let first = part.first, let last = part.last, Utf16.isLetter(first), Utf16.isLetter(last) else { return false }
        func inWord(_ at: Int) -> Bool {
            units.indices.contains(at) && (Utf16.isLetterOrDigit(units[at]) || units[at] == 0x27)
        }
        var at = Utf16.index(of: part, in: units)
        while let found = at {
            if !inWord(found - 1) && !inWord(found + part.count) { return true }
            at = Utf16.index(of: part, in: units, from: found + 1)
        }
        return false
    }
}
