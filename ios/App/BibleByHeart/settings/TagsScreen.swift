import Core
import UIKit

/// The tags, one row each with how many passages carry it. A tap on a row opens that tag's
/// screen through `openTag`. The page is read by `loadPage`, on the main thread, each time it
/// comes into view, so a tag changed on its own screen shows its new count, or is gone once no
/// passage carries it.
@MainActor
final class TagsScreen: Screen {
    typealias Load = (@escaping (Result<TagsPage, any Error>) -> Void) -> Void

    private let theme: () -> Theme
    private let clock: FrameClock
    private let strings: Strings
    private let loadPage: Load
    private let openTag: (String) -> Void
    let report: () -> Void
    private let restoredScrollY: CGFloat?

    private var frame: SettingsFrame?

    /// Holds the group of tags.
    private let body = UIStackView()

    /// The card of tags; nil while there are none.
    private var card: FoldingRows?

    init(
        kind: String,
        theme: @escaping () -> Theme,
        clock: FrameClock,
        strings: Strings,
        loadPage: @escaping Load,
        openTag: @escaping (String) -> Void,
        report: @escaping () -> Void,
        restoredScrollY: CGFloat? = nil
    ) {
        self.theme = theme
        self.clock = clock
        self.strings = strings
        self.loadPage = loadPage
        self.openTag = openTag
        self.report = report
        self.restoredScrollY = restoredScrollY
        super.init(kind: kind)
    }

    override func createView() -> UIView {
        let frame = SettingsFrame(
            screen: self, theme: theme(), clock: clock, strings: strings, title: strings("settings_tags"),
            report: { [weak self] in self?.report() }, restoredScrollY: restoredScrollY)
        self.frame = frame
        body.axis = .vertical
        clear()
        card = nil
        frame.column.setCustomSpacing(CGFloat(Metrics.spaceXXL), after: frame.column.arrangedSubviews.last ?? body)
        frame.column.addArrangedSubview(body)
        frame.root.onShown = { [weak self] in self?.reload() }
        return frame.root
    }

    override func save(into state: inout JsonObject) { frame?.save(into: &state) }

    override func parts() -> [UIView] { frame?.column.arrangedSubviews ?? [] }

    /// Loads the tags and shows them; a page that does not load keeps the rows it had.
    func reload() {
        loadPage { [weak self] loaded in
            // A failure is in the device log already.
            guard let self, case .success(let page) = loaded else { return }
            self.render(page)
        }
    }

    /// Shows `shown`: one row a tag, a tag no longer there folding out, or a line saying there are none yet.
    private func render(_ shown: TagsPage) {
        let theme = theme()
        if shown.tags.isEmpty {
            clear()
            card = nil
            let empty = Label(theme: theme, style: .caption, text: strings("settings_tags_empty"), color: theme.palette.textSecond)
            empty.numberOfLines = 0
            body.addArrangedSubview(empty)
        } else {
            let rows = shown.tags.map { line -> (id: String, view: UIView) in
                let row = ListRow(theme: theme, clock: clock, title: line.name) { [weak self] in self?.openTag(line.id) }
                row.subtitle = strings.plural("tag_passages_count", line.passages)
                return (line.id, row)
            }
            (card ?? newCard(theme)).show(rows)
        }
        frame?.restoreScroll()
    }

    private func newCard(_ theme: Theme) -> FoldingRows {
        clear()
        let made = FoldingRows(theme: theme, clock: clock)
        RowGroup.add(to: body, theme: theme, heading: strings("settings_tags_heading"), card: made)
        card = made
        return made
    }

    private func clear() {
        for view in body.arrangedSubviews { view.removeFromSuperview() }
    }
}
