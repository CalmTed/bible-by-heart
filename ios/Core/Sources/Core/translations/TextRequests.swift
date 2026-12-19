/// Passage text that has to be fetched address by address, asked for by screens, through
/// `Requests`: each translation and address is fetched once at a time, arrived text is remembered
/// for the process, text that cannot come now is fetched again on `retry` and after a pause.
///
/// `fetch` gets the text on a worker and calls back on the main thread. Used on the main thread
/// only.
public final class TextRequests {
    private struct Key: Hashable {
        let translationId: String
        let address: Address
    }

    private let requests: Requests<Key, String>

    public init(
        afterPause: @escaping (_ block: @escaping () -> Void) -> Void = { _ in },
        fetch: @escaping (_ translationId: String, _ address: Address, _ onAnswer: @escaping (TranslationText.Answer) -> Void) -> Void
    ) {
        requests = Requests(
            fetch: { keys, onAnswer in
                for key in keys {
                    fetch(key.translationId, key.address) { onAnswer(key, TextRequests.fetched($0)) }
                }
            },
            afterPause: afterPause
        )
    }

    /// The text of `address` in `translationId` when it has arrived, else nil.
    public func text(_ translationId: String, _ address: Address) -> String? {
        requests.value(Key(translationId: translationId, address: address))
    }

    /// Hands `onText` the text of `address` in `translationId` once it arrives: at once when it
    /// has. Nil when the translation is known to have no such passage, so no text will ever come;
    /// `onMissing` runs when that is found out while waiting.
    @discardableResult
    public func ask(
        _ translationId: String,
        _ address: Address,
        onMissing: @escaping () -> Void = {},
        onText: @escaping (String) -> Void
    ) -> TextWait? {
        requests.ask(Key(translationId: translationId, address: address), onMissing: onMissing, onValue: onText)
    }

    /// Fetches again the text that could not come before and is still waited for.
    public func retry() { requests.retry() }

    private static func fetched(_ answer: TranslationText.Answer) -> Fetched<String> {
        switch answer {
        case .text(let text): .found(text)
        case .notFound: .notFound
        case .unavailable(let reason): .unavailable(reason)
        }
    }
}
