/// The text of a passage in the editor: the translation's text once it has come (`fetched`), and
/// the text changed by hand (`own`), which the passage keeps in place of it. `editing` is whether
/// the text is open as a field.
public struct EditedText: Hashable, Sendable {
    public var fetched: String?
    /// The text as changed by hand; nil while the passage keeps the translation's text.
    public var own: String?
    public var editing: Bool

    public init(fetched: String? = nil, own: String? = nil, editing: Bool = false) {
        self.fetched = fetched
        self.own = own
        self.editing = editing
    }

    /// The passage's text; nil while the translation's is on its way and nothing was typed.
    public var text: String? { own ?? fetched }

    /// The text can be added: it is there and holds more than spaces.
    public var ready: Bool { !(text ?? "").allSatisfy(\.isWhitespace) }

    /// The text differs from the translation's, so putting it back loses a hand change and asks first.
    public var canPutBack: Bool { fetched != nil && own != nil }

    /// Something was typed by hand that another address or translation would drop, so it asks first.
    public var typedByHand: Bool { !(own ?? "").allSatisfy(\.isWhitespace) }

    /// The translation's text came, with its characters that have a typeable twin turned into it,
    /// as the field turns them; a hand change stays, unless it is the same text.
    public func arrived(_ text: String) -> EditedText {
        let folded = Typeable.fold(text)
        return EditedText(fetched: folded, own: own == folded ? nil : own, editing: editing)
    }

    public func open() -> EditedText { EditedText(fetched: fetched, own: own, editing: true) }

    /// The field now holds `field`: the same as the translation's text is no hand change.
    public func typed(_ field: String) -> EditedText {
        EditedText(fetched: fetched, own: field == fetched ? nil : field, editing: editing)
    }

    public func done() -> EditedText { EditedText(fetched: fetched, own: own, editing: false) }

    public func putBack() -> EditedText { EditedText(fetched: fetched, own: nil, editing: editing) }
}
