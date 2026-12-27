import Core
import UIKit

/// Where an address is picked, on a screen of its own: the `AddressPickerView` with the
/// `translations` above the books, "My own text" last, starting from `translationId`, and the bug
/// beside the title. Back from the books leaves the picker. The screen opens at `pick`, a pick
/// that fits the translation's numbering. Own text names its books and numbers its verses as
/// `OwnText` says for `interfaceLanguage`. Add hands the translation and the address to `picked`;
/// the bug runs `report`.
@MainActor
final class AddressPickerScreen: Screen {
    private let theme: () -> Theme
    private let clock: FrameClock
    private let strings: Strings
    private let translations: [ShippedTranslation]
    private let interfaceLanguage: BookNameLanguage
    private let picked: (String, Address) -> Void
    /// The translation a picker goes back to when `translationId` is not offered.
    private let fallback: String
    let report: () -> Void

    private var startTranslationId: String
    private var startPick: AddressPick
    private var pickerView: AddressPickerView?

    init(
        kind: String,
        theme: @escaping () -> Theme,
        clock: FrameClock,
        strings: Strings,
        translations: [ShippedTranslation],
        interfaceLanguage: BookNameLanguage,
        translationId: String,
        pick: AddressPick,
        picked: @escaping (String, Address) -> Void,
        fallback: String,
        report: @escaping () -> Void
    ) {
        self.theme = theme
        self.clock = clock
        self.strings = strings
        self.translations = translations
        self.interfaceLanguage = interfaceLanguage
        startTranslationId = translationId
        startPick = pick
        self.picked = picked
        self.fallback = fallback
        self.report = report
        super.init(kind: kind)
    }

    /// The chosen translation's id, one of `translations` or `OwnText.id`.
    var translationId: String { pickerView?.translationId ?? startTranslationId }

    var pick: AddressPick { pickerView?.pick ?? startPick }

    override var stepsBackInside: Bool { pickerView?.canStepBack == true }

    override func stepBackInside() {
        pickerView?.stepBack()
    }

    override func parts() -> [UIView] { pickerView?.parts ?? [] }

    override func createView() -> UIView {
        let theme = theme()
        let strings = strings
        let clock = clock
        // A view built again, such as for another theme, opens where the one before it stood.
        startTranslationId = translationId
        startPick = pick
        let view = AddressPickerView(
            theme: theme, clock: clock, strings: strings, translations: translations, interfaceLanguage: interfaceLanguage,
            translationId: startTranslationId, pick: startPick,
            buttonText: { address in strings.format("address_picker_add", address) },
            heading: { [weak self] title in
                let row = ReportButton.titleRow(
                    theme: theme, clock: clock, strings: strings, title: title,
                    open: { self?.report() },
                    back: self?.makeBackButton(theme: theme, clock: clock, strings: strings))
                return Inset.frame(row, leading: 0, trailing: -ReportButton.reach)
            },
            picked: picked,
            fallback: fallback
        )
        view.backgroundColor = theme.color(theme.palette.background)
        pickerView = view
        return view
    }

    override func save(into state: inout JsonObject) {
        state[Self.translationKey] = .string(translationId)
        if let book = pick.book { state[Self.bookKey] = .integer(Int64(book)) }
        if let chapter = pick.chapter { state[Self.chapterKey] = .integer(Int64(chapter)) }
        if let start = pick.start { state[Self.startKey] = Self.verse(start) }
        if let end = pick.end { state[Self.endKey] = Self.verse(end) }
    }

    /// The translation a saved picker had chosen; nil when none was saved.
    static func translationId(_ state: JsonObject) -> String? {
        guard case .string(let id)? = state[translationKey] else { return nil }
        return id
    }

    /// The pick a saved picker had come to, not yet checked against any numbering.
    static func pick(_ state: JsonObject) -> AddressPick {
        AddressPick(
            book: number(state[bookKey]), chapter: number(state[chapterKey]), start: verse(state[startKey]), end: verse(state[endKey]))
    }

    private static func verse(_ verse: Verse) -> JsonValue {
        .array([.integer(Int64(verse.chapter)), .integer(Int64(verse.verse))])
    }

    private static func verse(_ value: JsonValue?) -> Verse? {
        guard case .array(let parts)? = value, parts.count == 2, let chapter = number(parts[0]), let verse = number(parts[1]) else {
            return nil
        }
        return Verse(chapter, verse)
    }

    private static func number(_ value: JsonValue?) -> Int? {
        guard case .integer(let n)? = value else { return nil }
        return Int(exactly: n)
    }

    private static let translationKey = "translation"
    private static let bookKey = "book"
    private static let chapterKey = "chapter"
    private static let startKey = "start"
    private static let endKey = "end"
}
