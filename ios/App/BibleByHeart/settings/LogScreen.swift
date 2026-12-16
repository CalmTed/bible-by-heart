import Core
import UIKit

/// The device log for the developer: its entries, newest first, each a line of time, kind, tag
/// and message, errors in the attention color. Two rows below the title share the log as text
/// through the share sheet and clear it.
///
/// It shows what `loadEntries` hands over, on the main thread, and calls `clearEntries` when the
/// person clears it; the entries are shown again once it is cleared.
@MainActor
final class LogScreen: Screen {
    typealias Load = (@escaping (Result<[LogEntry], any Error>) -> Void) -> Void

    private let theme: () -> Theme
    private let clock: FrameClock
    private let strings: Strings
    private let version: String
    private let loadEntries: Load
    private let clearEntries: (@escaping () -> Void) -> Void
    let report: () -> Void
    private let restoredScrollY: CGFloat?

    private var frame: SettingsFrame?

    /// Holds the entries group; it is built again on each load.
    private let entriesBox = UIStackView()

    /// The entries as last loaded; the share sheet sends them.
    private var entries: [LogEntry] = []

    init(
        kind: String,
        theme: @escaping () -> Theme,
        clock: FrameClock,
        strings: Strings,
        version: String,
        loadEntries: @escaping Load,
        clearEntries: @escaping (@escaping () -> Void) -> Void,
        report: @escaping () -> Void,
        restoredScrollY: CGFloat? = nil
    ) {
        self.theme = theme
        self.clock = clock
        self.strings = strings
        self.version = version
        self.loadEntries = loadEntries
        self.clearEntries = clearEntries
        self.report = report
        self.restoredScrollY = restoredScrollY
        super.init(kind: kind)
    }

    override func createView() -> UIView {
        let theme = theme()
        let frame = SettingsFrame(
            screen: self, theme: theme, clock: clock, strings: strings, title: strings("settings_log"),
            report: { [weak self] in self?.report() }, restoredScrollY: restoredScrollY)
        self.frame = frame
        var shareRow: ListRow?
        let share = ListRow(theme: theme, clock: clock, title: strings("settings_log_export")) { [weak self] in
            guard let shareRow else { return }
            self?.share(anchor: shareRow)
        }
        shareRow = share
        let clear = ListRow(theme: theme, clock: clock, title: strings("settings_log_clear")) { [weak self] in
            self?.clearEntries { [weak self] in self?.reload() }
        }
        RowGroup.add(to: frame.column, theme: theme, heading: strings("settings_log_actions"), rows: [share, clear])
        entriesBox.axis = .vertical
        frame.column.setCustomSpacing(CGFloat(Metrics.spaceXXL), after: frame.column.arrangedSubviews.last ?? entriesBox)
        frame.column.addArrangedSubview(entriesBox)
        reload()
        return frame.root
    }

    override func save(into state: inout JsonObject) { frame?.save(into: &state) }

    override func parts() -> [UIView] { frame?.column.arrangedSubviews ?? [] }

    /// Loads the entries and shows them; entries that do not load keep the ones shown.
    func reload() {
        loadEntries { [weak self] loaded in
            // A failure is in the device log already.
            guard let self, case .success(let shown) = loaded else { return }
            self.entries = shown
            self.render(shown)
        }
    }

    /// Builds the entries group of `shown`, or a line saying the log is empty.
    private func render(_ shown: [LogEntry]) {
        let theme = theme()
        for view in entriesBox.arrangedSubviews { view.removeFromSuperview() }
        let rows: [UIView] =
            shown.isEmpty
            ? [Self.padded(Label(theme: theme, style: .body, text: strings("settings_log_empty"), color: theme.palette.textSecond))]
            : shown.map { entry in
                let color = entry.kind == .error ? theme.palette.attention : theme.palette.text
                return Self.padded(Label(theme: theme, style: .body, text: LogText.line(entry, zone: .current), color: color))
            }
        RowGroup.add(to: entriesBox, theme: theme, heading: strings("settings_log_entries"), rows: rows)
        frame?.restoreScroll()
    }

    /// `label` with a small room around it inside the card.
    private static func padded(_ label: Label) -> UIView {
        label.numberOfLines = 0
        let room = UIStackView(arrangedSubviews: [label])
        room.isLayoutMarginsRelativeArrangement = true
        let inset = CGFloat(Metrics.spaceS)
        room.directionalLayoutMargins = NSDirectionalEdgeInsets(top: inset, leading: inset, bottom: inset, trailing: inset)
        return room
    }

    /// Opens the share sheet with the log as text, its first line naming the app's version,
    /// pointing at `anchor` where the sheet is a popover.
    private func share(anchor: UIView) {
        guard var presenter = frame?.root.window?.rootViewController else { return }
        while let shown = presenter.presentedViewController { presenter = shown }
        let item = LogShareItem(text: LogText.export(version, entries, zone: .current), subject: strings("settings_log_share_subject"))
        let sheet = UIActivityViewController(activityItems: [item], applicationActivities: nil)
        sheet.popoverPresentationController?.sourceView = anchor
        presenter.present(sheet, animated: true)
    }
}

/// The log as text for the share sheet, with `subject` as the subject line where the target has
/// one, such as mail.
private final class LogShareItem: NSObject, UIActivityItemSource {
    private let text: String
    private let subject: String

    init(text: String, subject: String) {
        self.text = text
        self.subject = subject
    }

    func activityViewControllerPlaceholderItem(_ activityViewController: UIActivityViewController) -> Any { text }

    func activityViewController(
        _ activityViewController: UIActivityViewController, itemForActivityType activityType: UIActivity.ActivityType?
    ) -> Any? { text }

    func activityViewController(
        _ activityViewController: UIActivityViewController, subjectForActivityType activityType: UIActivity.ActivityType?
    ) -> String { subject }
}
