/// Passage text from bbh-api, the one text source of every translation that has one. The call
/// blocks: run it on the task executor, never on the main thread.
///
/// The server serves text already made typeable; the text is checked again here, and a character
/// outside its language's `Typeable` whitelist is reported as a data defect through `report`,
/// with the translation and address. The text itself is handed on as served, so nothing of it is
/// lost unseen and the person can still correct it by hand.
public final class TranslationText: Sendable {
    /// The ESV's id, whose text the API proxies from Crossway. Its text is never bundled nor synced.
    public static let esv = "esv"

    private static let notFoundStatus = 404

    public enum Answer: Equatable, Sendable {
        case text(String)

        /// The translation has no such passage, or the server does not know the translation.
        case notFound

        /// No text for now: offline, the server refused or answered unreadably. For the log.
        case unavailable(String)
    }

    private let api: ApiClient
    private let report: @Sendable (String) -> Void

    public init(api: ApiClient, report: @escaping @Sendable (String) -> Void = { print("TranslationText: \($0)") }) {
        self.api = api
        self.report = report
    }

    /// The text of `address` in `translationId`, from `cached` when this device has it, otherwise
    /// fetched and handed to `keep`, which decides whether to keep it.
    public func text(
        _ translationId: String,
        _ address: Address,
        cached: (String, Address) throws -> String?,
        keep: (String, Address, String) throws -> Void
    ) rethrows -> Answer {
        if let text = try cached(translationId, address) { return .text(text) }
        let answer = fetch(translationId, address)
        if case .text(let text) = answer { try keep(translationId, address, text) }
        return answer
    }

    /// The text of `address` in the translation the API knows as `translationId`.
    public func fetch(_ translationId: String, _ address: Address) -> Answer {
        switch api.call(.get, .translationPassage, query: Self.query(translationId, address)) {
        case .ok(let body): read(body, translationId, address)
        case .refused(let status, let message):
            status == Self.notFoundStatus ? .notFound : .unavailable("refused \(status): \(message)")
        case .noAnswer(let reason): .unavailable(reason)
        case .incompatible(let serverVersion): .unavailable("incompatible server \(serverVersion)")
        }
    }

    /// The address on the API's query string, which counts chapters and verses from 0.
    private static func query(_ translationId: String, _ address: Address) -> [(String, String)] {
        var query = [
            ("translationId", translationId),
            ("bookIndex", String(address.book)),
            ("startChapterNum", String(address.startChapter - 1)),
            ("startVerseNum", String(address.startVerse - 1)),
        ]
        if let endChapter = address.endChapter, let endVerse = address.endVerse {
            query.append(("endChapterNum", String(endChapter - 1)))
            query.append(("endVerseNum", String(endVerse - 1)))
        }
        return query
    }

    private func read(_ body: String, _ translationId: String, _ address: Address) -> Answer {
        let answer = try? Json.decode(body)
        guard case .string(let text) = answer?["text"], !text.allSatisfy(\.isWhitespace) else {
            return .unavailable("the passage answer is not the API's")
        }
        let place = "\(translationId) \(address.format(.english))"
        var languageCode: String?
        if case .string(let code) = answer?["language"] { languageCode = code }
        if let language = languageCode.flatMap(BookNameLanguage.of) {
            let untypeable = Typeable.untypeable(text, language)
            if !untypeable.isEmpty {
                report("Untypeable characters in \(place): \(untypeable.map(Typeable.describe).joined(separator: ", "))")
            }
        } else {
            report("Text of \(place) not checked: language \(languageCode ?? "null") has no typeable whitelist")
        }
        return .text(text)
    }
}
