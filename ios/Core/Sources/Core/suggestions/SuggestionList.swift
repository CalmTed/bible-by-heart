/// Which list of suggestions a picker shows: the one bbh-api serves, so a passage added, removed or
/// moved on its admin page shows with no new version of the app; the one the app ships when the
/// server does not answer within `waitMs`, or answers a list this app cannot read.
///
/// The served list is kept for the process and shown at once from then on, while the server is asked
/// again for the next picker. An answer that comes after a list was shown is kept for the next one
/// too, so the passages never change under the finger. Call it on the main thread; `serve` and
/// `ship` work elsewhere and answer there, and `later` runs its work there after the milliseconds
/// given.
public final class SuggestionList {
    public typealias Answer = (Result<Suggestions, any Error>) -> Void

    /// How long a picker waits for the server: long enough for a slow connection, short enough not to seem stuck.
    public static let waitMs = 2_500

    private let serve: (@escaping Answer) -> Void
    private let ship: (@escaping Answer) -> Void
    private let later: (_ millis: Int, _ work: @escaping () -> Void) -> Void
    private let report: (String, any Error) -> Void
    private var served: Suggestions?

    public init(
        serve: @escaping (@escaping Answer) -> Void,
        ship: @escaping (@escaping Answer) -> Void,
        later: @escaping (_ millis: Int, _ work: @escaping () -> Void) -> Void,
        report: @escaping (String, any Error) -> Void
    ) {
        self.serve = serve
        self.ship = ship
        self.later = later
        self.report = report
    }

    public func load(_ onLoaded: @escaping Answer) {
        let kept = served
        var settled = kept != nil
        if let kept { onLoaded(.success(kept)) }
        let shipped = { [ship] in
            if settled { return }
            settled = true
            ship(onLoaded)
        }
        serve { answer in
            switch answer {
            case .success(let list):
                self.served = list
                if !settled {
                    settled = true
                    onLoaded(answer)
                }
            case .failure(let error):
                self.report("Suggestions not served", error)
                shipped()
            }
        }
        if !settled { later(Self.waitMs, shipped) }
    }

    /// The list `api` serves. The call blocks: run it on the task executor.
    public static func fetch(_ api: ApiClient) throws -> Suggestions {
        switch api.call(.get, .suggestionList) {
        case .ok(let body): try Suggestions.read(body)
        case .refused(let status, let message): throw NotServed("refused \(status): \(message)")
        case .noAnswer(let reason): throw NotServed(reason)
        case .incompatible(let serverVersion): throw NotServed("incompatible server \(serverVersion)")
        }
    }

    /// Why the server gave no list.
    public struct NotServed: Error, CustomStringConvertible {
        public let description: String

        public init(_ description: String) { self.description = description }
    }
}
