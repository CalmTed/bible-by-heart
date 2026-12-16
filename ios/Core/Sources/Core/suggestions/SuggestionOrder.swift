/// The order a picker offers suggested passages in to a person reading the translation
/// `translationId`, whose books are named in `language`. Before any choice it is the passages'
/// popularity among people reading in that language. Each chosen passage then lifts the passages
/// learned with it above every passage learned with fewer choices, and lifts those of its theme a
/// little, so a theme the person keeps choosing comes forward a few steps but never past a passage
/// learned with a choice. Passages the translation lacks are never offered.
public struct SuggestionOrder: Sendable {
    /// The popularity range counts this many tenths per step, from the least popular up.
    private static let tenths = 10

    /// Each chosen passage of the same theme: three tenths of the popularity range.
    private static let themeTenths = 3

    /// A theme lifts a passage by at most six tenths of the popularity range, two choices' worth.
    private static let themeCapTenths = 6

    /// A link to a chosen passage: more than the whole popularity range and the largest theme
    /// lift together, so it outweighs both.
    private static let linkTenths = tenths + themeCapTenths

    private let suggestions: Suggestions
    private let offered: [SuggestedPassage]

    public init(_ suggestions: Suggestions, _ language: BookNameLanguage, _ translationId: String) {
        self.suggestions = suggestions
        offered = suggestions.popular(language).filter { $0.addressIn(translationId) != nil }
    }

    /// The passages not among `choices`, the likeliest next choice first; a choice counts once.
    public func after(_ choices: [SuggestedPassage]) -> [SuggestedPassage] {
        var chosenIds = Set<String>()
        let chosen = choices.filter { chosenIds.insert($0.id).inserted }
        var links: [String: Int] = [:]
        for passage in chosen {
            for linked in suggestions.learnedWith(passage) { links[linked.id, default: 0] += 1 }
        }
        var themes: [SuggestionTheme: Int] = [:]
        for passage in chosen { themes[passage.theme, default: 0] += 1 }
        // Scored in whole tenths of a popularity step, so equal scores are exactly equal; passages
        // scored alike stay in the order of popularity.
        let steps = offered.count
        return offered.enumerated()
            .filter { !chosenIds.contains($0.element.id) }
            .map { item -> (score: Int, rank: Int, passage: SuggestedPassage) in
                let (rank, passage) = (item.offset, item.element)
                let themeLift = min(Self.themeTenths * (themes[passage.theme] ?? 0), Self.themeCapTenths)
                let score = Self.tenths * (steps - rank) +
                    Self.linkTenths * steps * (links[passage.id] ?? 0) +
                    themeLift * steps
                return (score, rank, passage)
            }
            .sorted { $0.score != $1.score ? $0.score > $1.score : $0.rank < $1.rank }
            .map(\.passage)
    }
}
