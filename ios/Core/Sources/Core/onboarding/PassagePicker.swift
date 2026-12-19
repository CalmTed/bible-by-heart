/// The suggested passages the onboarding picker offers in `translation`, and which of them the
/// person has chosen. They are laid out three ways: `shown`, the recommendations, likeliest next
/// choice first; `topics`; and `inBibleOrder`. A passage can be chosen in any of them.
///
/// The recommendations in sight never move under the finger: a choice changes only the order of
/// those not yet shown, which `showMore` brings in. Topics and Bible order never change with the
/// choices.
///
/// A topic shows its `topicPassages` most learned passages until it is opened, then all of them.
///
/// The passages the person has saved already, `held`, are left out wherever the picker's translation
/// is theirs, as saving them again would add nothing; the recommendations follow them, saved in any
/// translation, as they follow the choices. A suggestion that shares verses with a saved or chosen
/// passage is left out too, so the same verses are never offered twice.
///
/// `shownIds`, `chosenIds` and `openedCodes` restore a picker as it was left; ids the translation
/// does not offer, and codes no topic has, are dropped.
public final class PassagePicker {
    /// How many passages come into sight at a time.
    public static let batch = 8

    /// How many passages a topic shows until it is opened.
    public static let topicPassages = 3

    /// A passage the person has saved: its translation, nil for own text, and its address.
    public struct Held: Equatable, Sendable {
        public let translationId: String?
        public let address: Address

        public init(_ translationId: String?, _ address: Address) {
            self.translationId = translationId
            self.address = address
        }
    }

    /// A topic and its passages, most learned first.
    public struct Topic: Equatable, Sendable {
        public let theme: SuggestionTheme
        public let passages: [SuggestedPassage]

        public init(_ theme: SuggestionTheme, _ passages: [SuggestedPassage]) {
            self.theme = theme
            self.passages = passages
        }
    }

    private let suggestions: Suggestions
    private let held: [Held]

    public private(set) var translation: ShippedTranslation

    private var order: SuggestionOrder

    /// The suggestions the person has saved in some translation; they lift the recommendations.
    private let lifting: [SuggestedPassage]

    /// Every passage the translation is offered before the choices, most popular first.
    private var base: [SuggestedPassage]

    /// Every passage the translation is offered now, most popular first: `base` without those
    /// sharing verses with a choice.
    private var offered: [SuggestedPassage]
    private var offeredById: [String: SuggestedPassage]

    /// The recommendations in sight, top to bottom.
    public private(set) var shown: [SuggestedPassage]

    /// The chosen passages, in the order they were chosen.
    public private(set) var chosen: [SuggestedPassage]

    /// Each topic the translation has passages of, in the topics' own order, with them most learned first.
    public private(set) var topics: [Topic] = []

    /// Every passage the translation is offered, in the order of its addresses in the Bible.
    public private(set) var inBibleOrder: [SuggestedPassage] = []

    /// The topics opened to all their passages; they stay open in every translation.
    public private(set) var opened: Set<SuggestionTheme>

    public init(
        _ suggestions: Suggestions,
        _ translation: ShippedTranslation,
        shownIds: [String] = [],
        chosenIds: [String] = [],
        openedCodes: [String] = [],
        held: [Held] = []
    ) {
        self.suggestions = suggestions
        self.held = held
        self.translation = translation
        order = SuggestionOrder(suggestions, translation.language, translation.id)
        lifting = Self.liftingOf(suggestions, held)
        base = Self.offeredIn(translation, order, held)
        offered = base
        let byId = Self.byId(base)
        offeredById = byId
        shown = Self.distinct(shownIds).compactMap { byId[$0] }
        chosen = Self.distinct(chosenIds).compactMap { byId[$0] }
        opened = Set(suggestions.themes.filter { openedCodes.contains($0.code) })
        applyChoices()
        topUp(Self.batch)
    }

    /// The passages of `topic` in sight: its most learned ones, or all of them once it is opened.
    public func inSight(_ topic: Topic) -> [SuggestedPassage] {
        opened.contains(topic.theme) ? topic.passages : Array(topic.passages.prefix(Self.topicPassages))
    }

    /// Whether opening `topic` would bring more of its passages into sight.
    public func canOpen(_ topic: Topic) -> Bool {
        !opened.contains(topic.theme) && topic.passages.count > Self.topicPassages
    }

    /// Opens `topic` to all its passages, and returns those that came into sight, in their order.
    @discardableResult
    public func open(_ topic: Topic) -> [SuggestedPassage] {
        guard canOpen(topic) else { return [] }
        opened.insert(topic.theme)
        return Array(topic.passages.dropFirst(Self.topicPassages))
    }

    /// Whether `showMore` has recommendations left to bring; a passage chosen elsewhere is not
    /// one, nor one saved in another translation, which the recommendations follow instead.
    public var hasMore: Bool {
        let chosenElsewhere = chosen.filter { !shown.contains($0) }.count
        let liftingLeft = lifting.filter { offeredById[$0.id] != nil && !shown.contains($0) && !chosen.contains($0) }.count
        return shown.count + chosenElsewhere + liftingLeft < offered.count
    }

    public func isChosen(_ passage: SuggestedPassage) -> Bool { chosen.contains(passage) }

    /// Chooses `passage`, or lets it go when it is chosen. Returns whether it is chosen now; a
    /// passage the translation is not offered is left as it is.
    @discardableResult
    public func toggle(_ passage: SuggestedPassage) -> Bool {
        guard offeredById[passage.id] == passage else { return false }
        if let at = chosen.firstIndex(of: passage) { chosen.remove(at: at) } else { chosen.append(passage) }
        applyChoices()
        return chosen.contains(passage)
    }

    /// Brings a few more recommendations into sight, the likeliest next choices first, and returns them.
    @discardableResult
    public func showMore() -> [SuggestedPassage] {
        let before = shown.count
        topUp(before + Self.batch)
        return Array(shown.dropFirst(before))
    }

    /// Switches to the translation `next`. Every passage reads differently there, so the whole list
    /// is laid out again: the chosen passages the translation has stay chosen, at the top, and
    /// the likeliest next choices follow, as many as were in sight.
    public func switchTo(_ next: ShippedTranslation) {
        guard next != translation else { return }
        let count = shown.count
        translation = next
        order = SuggestionOrder(suggestions, next.language, next.id)
        base = Self.offeredIn(next, order, held)
        let byId = Self.byId(base)
        chosen = chosen.compactMap { byId[$0.id] }
        shown = chosen
        applyChoices()
        topUp(max(count, Self.batch))
    }

    /// Lays `offered` out again from `base`: a passage that shares verses with a chosen one is not
    /// offered, so it leaves the topics, the Bible order and the recommendations; a chosen passage
    /// stays. Unchoosing brings it back, but never into the recommendations in sight.
    private func applyChoices() {
        let id = translation.id
        let chosenAddresses = chosen.compactMap { $0.addressIn(id) }
        offered = base.filter { passage in
            if chosen.contains(passage) { return true }
            guard let address = passage.addressIn(id) else { return true }
            return !chosenAddresses.contains { $0.sharesVerse(with: address) }
        }
        offeredById = Self.byId(offered)
        topics = Self.topicsOf(offered, suggestions.themes)
        inBibleOrder = Self.inBibleOrderOf(offered, id)
        shown = shown.filter { offeredById[$0.id] != nil }
    }

    /// Fills the recommendations in sight up to `count` passages with the likeliest next choices.
    /// A passage chosen elsewhere is not brought in: it is already chosen.
    private func topUp(_ count: Int) {
        guard shown.count < count else { return }
        let inSight = Set(shown.map(\.id))
        let next = order.after(chosen + lifting).filter { offeredById[$0.id] != nil && !inSight.contains($0.id) }
        shown += next.prefix(count - shown.count)
    }

    /// The passages `translation` is offered, most popular first, without those that share verses
    /// with a passage the person has saved in it: saving one of them already covers it.
    private static func offeredIn(_ translation: ShippedTranslation, _ order: SuggestionOrder, _ held: [Held]) -> [SuggestedPassage] {
        let saved = savedIn(translation.id, held)
        return order.after([]).filter { passage in
            guard let address = passage.addressIn(translation.id) else { return false }
            return !saved.contains { $0.sharesVerse(with: address) }
        }
    }

    private static func liftingOf(_ suggestions: Suggestions, _ held: [Held]) -> [SuggestedPassage] {
        let translationIds = distinct(held.compactMap(\.translationId))
        let saved = translationIds.flatMap { id in
            let addresses = savedIn(id, held)
            return suggestions.passages.filter { passage in passage.addressIn(id).map { addresses.contains($0) } ?? false }
        }
        var seen = Set<String>()
        return saved.filter { seen.insert($0.id).inserted }
    }

    /// The addresses of the passages the person has saved in the translation `translationId`.
    private static func savedIn(_ translationId: String, _ held: [Held]) -> Set<Address> {
        Set(held.filter { $0.translationId == translationId }.map(\.address))
    }

    /// `passages`, in the order of popularity they keep, grouped by topic.
    private static func topicsOf(_ passages: [SuggestedPassage], _ themes: [SuggestionTheme]) -> [Topic] {
        let byTheme = Dictionary(grouping: passages, by: \.theme)
        return themes.compactMap { theme in byTheme[theme].map { Topic(theme, $0) } }
    }

    private static func inBibleOrderOf(_ passages: [SuggestedPassage], _ translationId: String) -> [SuggestedPassage] {
        passages.enumerated().sorted { a, b in
            let (left, right) = (a.element.addressIn(translationId), b.element.addressIn(translationId))
            if left != right {
                guard let left else { return true }
                guard let right else { return false }
                return left < right
            }
            return a.offset < b.offset
        }.map(\.element)
    }

    private static func byId(_ passages: [SuggestedPassage]) -> [String: SuggestedPassage] {
        Dictionary(passages.map { ($0.id, $0) }, uniquingKeysWith: { first, _ in first })
    }

    private static func distinct(_ items: [String]) -> [String] {
        var seen = Set<String>()
        return items.filter { seen.insert($0).inserted }
    }
}
