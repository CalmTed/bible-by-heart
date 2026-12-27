import Core
import UIKit

/// The train modes: one row per mode with how many passages a session of it takes, the one a
/// session starts with marked. A tap on a row makes it the one a session starts with, at once; a
/// disabled mode cannot be chosen. Edit at a row's end opens the mode through `openEditor`. "Add a
/// mode" adds one more while the page holds fewer than `TrainModesPage.maxModes`.
///
/// It shows what `loadPage` hands over, on the main thread, each time it comes into view, so a
/// mode changed in its editor shows as it is now; it calls `chooseActive` and `addMode` for what
/// the person chooses, each storing on a worker and calling back on the main thread.
@MainActor
final class TrainModesScreen: Screen {
    typealias Load = (@escaping (Result<TrainModesPage, any Error>) -> Void) -> Void

    private let theme: () -> Theme
    private let clock: FrameClock
    private let strings: Strings
    private let loadPage: Load
    private let chooseActive: (String, @escaping () -> Void) -> Void
    private let addMode: (String, @escaping () -> Void) -> Void
    private let openEditor: (String) -> Void
    let report: () -> Void
    private let restoredScrollY: CGFloat?

    private var frame: SettingsFrame?

    /// Holds the group of modes.
    private var body = UIStackView()

    /// The card of modes; nil until they are loaded.
    private var card: FoldingRows?

    /// The page as last loaded; nil until it is loaded.
    private var page: TrainModesPage?

    /// The mode a session starts with as shown; a tap changes it before it is stored.
    private var starting: String?

    init(
        kind: String,
        theme: @escaping () -> Theme,
        clock: FrameClock,
        strings: Strings,
        loadPage: @escaping Load,
        chooseActive: @escaping (String, @escaping () -> Void) -> Void,
        addMode: @escaping (String, @escaping () -> Void) -> Void,
        openEditor: @escaping (String) -> Void,
        report: @escaping () -> Void,
        restoredScrollY: CGFloat? = nil
    ) {
        self.theme = theme
        self.clock = clock
        self.strings = strings
        self.loadPage = loadPage
        self.chooseActive = chooseActive
        self.addMode = addMode
        self.openEditor = openEditor
        self.report = report
        self.restoredScrollY = restoredScrollY
        super.init(kind: kind)
    }

    override func createView() -> UIView {
        let frame = SettingsFrame(
            screen: self, theme: theme(), clock: clock, strings: strings, title: strings("settings_train_modes"),
            report: { [weak self] in self?.report() }, restoredScrollY: restoredScrollY)
        self.frame = frame
        body = UIStackView()
        body.axis = .vertical
        card = nil
        frame.column.setCustomSpacing(CGFloat(Metrics.spaceXXL), after: frame.column.arrangedSubviews.last ?? body)
        frame.column.addArrangedSubview(body)
        frame.root.onShown = { [weak self] in self?.reload() }
        return frame.root
    }

    override func save(into state: inout JsonObject) { frame?.save(into: &state) }

    override func parts() -> [UIView] { frame?.column.arrangedSubviews ?? [] }

    /// Loads the page and shows it; a page that does not load keeps the rows it had.
    func reload() {
        loadPage { [weak self] loaded in
            // A failure is in the device log already.
            guard let self, case .success(let shown) = loaded else { return }
            self.page = shown
            self.starting = shown.startingId
            self.render(shown)
        }
    }

    /// Shows `shown`: its modes, a deleted one folding out, then the add row while there is room for one.
    private func render(_ shown: TrainModesPage) {
        let theme = theme()
        var rows = shown.modes.map { (id: $0.id, view: modeRow(theme, $0)) }
        if shown.canAdd { rows.append((id: Self.addRowId, view: addRow(theme))) }
        (card ?? newCard(theme)).show(rows)
        frame?.restoreScroll()
    }

    private func newCard(_ theme: Theme) -> FoldingRows {
        let made = FoldingRows(theme: theme, clock: clock)
        RowGroup.add(to: body, theme: theme, heading: strings("settings_train_modes_heading"), card: made)
        card = made
        return made
    }

    /// A row for `line`: its name or a placeholder, how many passages it takes, a check when a
    /// session starts with it, and Edit at its end, a link of its own beside the row.
    private func modeRow(_ theme: Theme, _ line: TrainModesPage.Line) -> UIView {
        let chosen = line.id == starting
        let name = line.name.isEmpty ? strings("settings_train_mode_unnamed") : line.name
        let row = ListRow(theme: theme, clock: clock, title: name) { [weak self] in self?.choose(line.id) }
        row.subtitle =
            line.enabled ? strings.plural("home_train_mode_passages", line.passages) : strings("settings_train_mode_off")
        if chosen {
            let check = ArtworkView(CheckIcon.of(theme.palette.accent), theme: theme, height: Self.check)
            check.isAccessibilityElement = false
            NSLayoutConstraint.activate([check.widthAnchor.constraint(equalToConstant: CGFloat(Self.check))])
            row.setTrailing(check)
        }
        row.accessibilityTraits = chosen ? [.button, .selected] : .button
        row.isEnabled = line.enabled
        let edit = TextLink(theme: theme, clock: clock, title: strings("settings_train_mode_edit_link")) { [weak self] in
            self?.openEditor(line.id)
        }
        edit.setContentHuggingPriority(.required, for: .horizontal)
        edit.setContentCompressionResistancePriority(.required, for: .horizontal)
        edit.accessibilityLabel = "\(strings("settings_train_mode_edit_link")): \(name)"
        let box = UIStackView(arrangedSubviews: [row, edit])
        box.axis = .horizontal
        box.alignment = .center
        box.isLayoutMarginsRelativeArrangement = true
        box.directionalLayoutMargins = NSDirectionalEdgeInsets(
            top: 0, leading: 0, bottom: 0, trailing: CGFloat(Metrics.screenEdge - TextLink.room))
        return box
    }

    /// "Add a mode" at the foot of the group; a tap adds a mode named "New mode" and shows the page again.
    private func addRow(_ theme: Theme) -> ListRow {
        var added: ListRow?
        let row = ListRow(theme: theme, clock: clock, title: strings("settings_train_mode_add")) { [weak self] in
            guard let self, let added, added.isEnabled else { return }
            // Off until the page is shown again, so a second tap cannot add a second mode.
            added.isEnabled = false
            self.addMode(self.strings("settings_train_mode_new")) { [weak self] in self?.reload() }
        }
        added = row
        return row
    }

    /// Makes `id` the mode a session starts with: the check moves at once and is stored.
    private func choose(_ id: String) {
        guard id != starting, let page else { return }
        starting = id
        render(page)
        chooseActive(id) {}
    }

    private static let check: Float = 20

    /// The add row's id among the modes'.
    private static let addRowId = "add"
}
