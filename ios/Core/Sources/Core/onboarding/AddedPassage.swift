/// A passage added by hand in the passage editor while choosing passages: its `passage` in the
/// translation `translationId` (or `OwnText.id`) with the tags `tags`. It stays `chosen` until it
/// is let go like any chosen passage, and is saved only with the chosen ones.
public struct AddedPassage: Equatable, Sendable {
    private static let translationKey = "translation"
    private static let addressKey = "address"
    private static let textKey = "text"
    private static let chosenKey = "chosen"

    public let translationId: String
    public let passage: ChosenPassage
    public let tags: TagChoice
    public var chosen: Bool

    public init(_ translationId: String, _ passage: ChosenPassage, _ tags: TagChoice, chosen: Bool = true) {
        self.translationId = translationId
        self.passage = passage
        self.tags = tags
        self.chosen = chosen
    }

    /// The passage as `read` reads it back. ESV text is left out: it is kept on the device only
    /// in its cache, and an ESV passage is saved without text of its own anyway.
    public func write() -> JsonObject {
        var state = JsonObject()
        state[Self.translationKey] = .string(translationId)
        state[Self.addressKey] = .array(passage.address.numbers().map { JsonValue.integer(Int64($0)) })
        if translationId != TranslationText.esv, let text = passage.text { state[Self.textKey] = .string(text) }
        state[Self.chosenKey] = .boolean(chosen)
        tags.write(into: &state)
        return state
    }

    /// The passage `write` wrote; nil when what was written does not make one.
    public static func read(_ state: JsonObject) -> AddedPassage? {
        guard case .string(let translationId)? = state[translationKey],
            case .array(let items)? = state[addressKey]
        else { return nil }
        let numbers = items.compactMap { item -> Int? in
            if case .integer(let number) = item { return Int(exactly: number) }
            return nil
        }
        guard numbers.count == items.count, let address = Address.of(numbers: numbers) else { return nil }
        var text: String?
        if case .string(let written)? = state[textKey] { text = written }
        var chosen = true
        if case .boolean(let on)? = state[chosenKey] { chosen = on }
        return AddedPassage(translationId, ChosenPassage(address, text), TagChoice.read(state), chosen: chosen)
    }
}
