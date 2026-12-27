import Core
import Foundation

/// What the passage pickers choose from, one per process so every picker shares it: the list of
/// suggestions (see `SuggestionList`), and the queues of the suggested passages' text, from
/// bbh-api many passages a request (the keys asked for in one turn of the main thread go
/// together, one request a translation), or address by address for a passage that has none
/// there (see `TextRequests`).
@MainActor
final class PickerSources {
    private let data: AppData

    init(data: AppData) {
        self.data = data
    }

    private lazy var list: SuggestionList = {
        let data = data
        return SuggestionList(
            serve: { onAnswer in
                let answer = OnMain(onAnswer)
                data.serveSuggestions { result in MainActor.assumeIsolated { answer.value(result) } }
            },
            ship: { onRead in
                let read = OnMain(onRead)
                // The folder may be kept as one, or its files laid in the bundle's root.
                guard
                    let file = Bundle.main.url(forResource: "suggestions", withExtension: "json", subdirectory: "assets")
                        ?? Bundle.main.url(forResource: "suggestions", withExtension: "json")
                else {
                    onRead(.failure(SuggestionList.NotServed("the app ships no suggestions")))
                    return
                }
                data.shippedSuggestions(file) { result in MainActor.assumeIsolated { read.value(result) } }
            },
            later: { millis, work in
                let work = OnMain(work)
                Later.run(afterMs: Int64(millis)) { work.value() }
            },
            report: { message, error in print("PickerSources: \(message): \(error)") }
        )
    }()

    /// Hands `onLoaded` the suggestions on the main thread: those bbh-api serves, or the ones the
    /// app ships when it does not answer.
    func loadSuggestions(_ onLoaded: @escaping (Result<Suggestions, any Error>) -> Void) {
        list.load(onLoaded)
    }

    /// The suggested passages' text from bbh-api.
    var suggestionTexts: Requests<SuggestionKey, SuggestionText> {
        if let built = builtSuggestionTexts { return built }
        let data = data
        let requests = Requests<SuggestionKey, SuggestionText>(
            fetch: { keys, onAnswer in
                let answer = OnMain(onAnswer)
                for (translationId, inTranslation) in Dictionary(grouping: keys, by: \.translationId) {
                    let waiting = OnMain(inTranslation)
                    data.fetchSuggestionTexts(translationId, inTranslation.map(\.passageId)) { found in
                        MainActor.assumeIsolated {
                            for key in waiting.value {
                                answer.value(key, Self.fetched(found[key.passageId]))
                            }
                        }
                    }
                }
            },
            later: { block in
                let block = OnMain(block)
                DispatchQueue.main.async { MainActor.assumeIsolated { block.value() } }
            },
            afterPause: Self.afterPause
        )
        builtSuggestionTexts = requests
        return requests
    }

    private var builtSuggestionTexts: Requests<SuggestionKey, SuggestionText>?

    /// Passage text address by address, kept on the device as `PassageTextCache` allows.
    var texts: TextRequests {
        if let built = builtTexts { return built }
        let data = data
        let requests = TextRequests(afterPause: Self.afterPause) { translationId, address, onAnswer in
            let answer = OnMain(onAnswer)
            data.fetchText(translationId, address) { text in MainActor.assumeIsolated { answer.value(text) } }
        }
        builtTexts = requests
        return requests
    }

    private var builtTexts: TextRequests?

    private static func afterPause(_ block: @escaping () -> Void) {
        let block = OnMain(block)
        Later.run(afterMs: requestPauseMs) { block.value() }
    }

    /// Fetches again the text that could not come and is still waited for, in the queues a
    /// picker has used: when the phone comes online.
    func retry() {
        builtTexts?.retry()
        builtSuggestionTexts?.retry()
    }

    private static func fetched(_ fetched: SuggestionTexts.Fetched?) -> Fetched<SuggestionText> {
        switch fetched {
        case .found(let text): .found(text)
        case .notFound: .notFound
        case .unavailable(let reason): .unavailable(reason)
        case nil: .unavailable("not fetched")
        }
    }
}
