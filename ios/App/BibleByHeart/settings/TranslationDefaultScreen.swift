import Core
import UIKit

/// The translation new passages start in: "Automatic" (by the interface's language) first, then
/// the `translations` offered, the one chosen marked. A tap stores the choice at once and calls
/// `chosen` on the main thread once it is stored; the page stays open.
///
/// It shows what `loadSettings` hands over, on the main thread, and stores through `changeSettings`.
@MainActor
final class TranslationDefaultScreen: Screen {
    private let theme: () -> Theme
    private let clock: FrameClock
    private let strings: Strings
    private let translations: [ShippedTranslation]
    private let loadSettings: SettingsScreen.Load
    private let changeSettings: SettingsScreen.Change
    private let chosen: (String?) -> Void
    let report: () -> Void
    private let restoredScrollY: CGFloat?

    private var frame: SettingsFrame?

    /// The chosen translation's id; nil for automatic.
    private var current: String?

    /// Whether the stored choice was read; no row is marked before.
    private var loaded = false

    /// Each choice with its row and check, to mark the chosen one.
    private var options: [(id: String?, row: ListRow, check: UIView)] = []

    init(
        kind: String,
        theme: @escaping () -> Theme,
        clock: FrameClock,
        strings: Strings,
        translations: [ShippedTranslation],
        loadSettings: @escaping SettingsScreen.Load,
        changeSettings: @escaping SettingsScreen.Change,
        chosen: @escaping (String?) -> Void,
        report: @escaping () -> Void,
        restoredScrollY: CGFloat? = nil
    ) {
        self.theme = theme
        self.clock = clock
        self.strings = strings
        self.translations = translations
        self.loadSettings = loadSettings
        self.changeSettings = changeSettings
        self.chosen = chosen
        self.report = report
        self.restoredScrollY = restoredScrollY
        super.init(kind: kind)
    }

    override func createView() -> UIView {
        let theme = theme()
        let frame = SettingsFrame(
            screen: self, theme: theme, clock: clock, strings: strings, title: strings("settings_translation_default"),
            report: { [weak self] in self?.report() }, restoredScrollY: restoredScrollY)
        self.frame = frame
        var rows = [option(nil, strings("settings_translation_automatic"), line: strings("settings_translation_automatic_line"))]
        rows += translations.map { option($0.id, $0.name, line: nil) }
        RowGroup.add(to: frame.column, theme: theme, heading: strings("settings_translation_heading"), rows: rows)
        mark()
        loadSettings { [weak self] loaded in
            // A failure is in the device log already.
            guard let self, case .success(let page) = loaded else { return }
            self.current = page.settings.defaultTranslationId
            self.loaded = true
            self.mark()
            self.frame?.restoreScroll()
        }
        return frame.root
    }

    override func save(into state: inout JsonObject) { frame?.save(into: &state) }

    override func parts() -> [UIView] { frame?.column.arrangedSubviews ?? [] }

    /// A row for `id` (nil for automatic), with a check at its end when it is the chosen one.
    private func option(_ id: String?, _ name: String, line: String?) -> ListRow {
        let theme = theme()
        let check = ArtworkView(CheckIcon.of(theme.palette.accent), theme: theme, height: Self.check)
        check.isAccessibilityElement = false
        NSLayoutConstraint.activate([check.widthAnchor.constraint(equalToConstant: CGFloat(Self.check))])
        let row = ListRow(theme: theme, clock: clock, title: name) { [weak self] in self?.choose(id) }
        if let line { row.subtitle = line }
        row.setTrailing(check)
        options.append((id, row, check))
        return row
    }

    /// Stores `id` as the translation new passages start in; the check moves at once and back
    /// again when it is not stored.
    private func choose(_ id: String?) {
        guard loaded, id != current else { return }
        let previous = current
        current = id
        mark()
        changeSettings(
            { settings in
                var next = settings
                next.defaultTranslationId = id
                return next
            },
            { [weak self] stored in
                guard let self else { return }
                switch stored {
                case .success: self.chosen(id)
                case .failure:
                    if self.current == id { self.current = previous }
                    self.mark()
                }
            })
    }

    /// Marks the chosen row, for the eye and for VoiceOver.
    private func mark() {
        for option in options {
            let chosen = loaded && option.id == current
            option.check.alpha = chosen ? 1 : 0
            option.row.accessibilityTraits = chosen ? [.button, .selected] : .button
        }
    }

    private static let check: Float = 20
}
