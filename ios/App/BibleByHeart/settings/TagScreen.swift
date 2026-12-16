import Core
import UIKit

/// One tag: its name, the train modes that include or leave it out (a tap opens that mode through
/// `openMode`), and its passages, each with a round + to put the tag on or − to take it off. Each
/// change is stored through `setTagged`, then the screen is read again by `loadTag`, as it is each
/// time it comes into view, so a train mode changed in its editor shows whether it still uses the tag.
@MainActor
final class TagScreen: Screen {
    typealias Load = (String, @escaping (Result<TagDetail?, any Error>) -> Void) -> Void
    typealias SetTagged = (_ tagId: String, _ passageId: String, _ on: Bool, _ onStored: @escaping () -> Void) -> Void

    private let theme: () -> Theme
    private let clock: FrameClock
    private let strings: Strings
    let tagId: String
    private let interfaceLanguage: BookNameLanguage
    private let loadTag: Load
    private let setTagged: SetTagged
    private let openMode: (String) -> Void
    let report: () -> Void
    private let restoredScrollY: CGFloat?

    private var frame: SettingsFrame?

    /// Holds the sections; it is built again on each load.
    private let body = UIStackView()

    init(
        kind: String,
        theme: @escaping () -> Theme,
        clock: FrameClock,
        strings: Strings,
        tagId: String,
        interfaceLanguage: BookNameLanguage,
        loadTag: @escaping Load,
        setTagged: @escaping SetTagged,
        openMode: @escaping (String) -> Void,
        report: @escaping () -> Void,
        restoredScrollY: CGFloat? = nil
    ) {
        self.theme = theme
        self.clock = clock
        self.strings = strings
        self.tagId = tagId
        self.interfaceLanguage = interfaceLanguage
        self.loadTag = loadTag
        self.setTagged = setTagged
        self.openMode = openMode
        self.report = report
        self.restoredScrollY = restoredScrollY
        super.init(kind: kind)
    }

    override func createView() -> UIView {
        // The title is the tag's name, once it is read.
        let frame = SettingsFrame(
            screen: self, theme: theme(), clock: clock, strings: strings, title: "",
            report: { [weak self] in self?.report() }, restoredScrollY: restoredScrollY)
        self.frame = frame
        body.axis = .vertical
        frame.column.setCustomSpacing(CGFloat(Metrics.spaceXXL), after: frame.column.arrangedSubviews.last ?? body)
        frame.column.addArrangedSubview(body)
        frame.root.onShown = { [weak self] in self?.reload() }
        return frame.root
    }

    override func save(into state: inout JsonObject) {
        state[Self.tagIdKey] = .string(tagId)
        frame?.save(into: &state)
    }

    /// The id of the tag a saved screen was open on.
    static func tagId(_ state: JsonObject) -> String? {
        guard case .string(let id)? = state[tagIdKey] else { return nil }
        return id
    }

    private static let tagIdKey = "tagId"

    override func parts() -> [UIView] { frame?.column.arrangedSubviews ?? [] }

    /// Reads the tag and shows it; a tag that is gone or does not load keeps the rows it had.
    func reload() {
        loadTag(tagId) { [weak self] loaded in
            // A failure is in the device log already.
            guard let self, case .success(let detail?) = loaded else { return }
            self.render(detail)
        }
    }

    /// Builds the sections of `shown`: the train modes that use the tag, then the passages.
    private func render(_ shown: TagDetail) {
        let theme = theme()
        frame?.title.show(shown.tag.name)
        for view in body.arrangedSubviews { view.removeFromSuperview() }
        if !shown.modes.isEmpty {
            let rows = shown.modes.map { use in
                let name = use.name.isEmpty ? strings("settings_train_mode_unnamed") : use.name
                let row = ListRow(theme: theme, clock: clock, title: name) { [weak self] in self?.openMode(use.id) }
                row.subtitle = strings(use.include ? "tag_mode_includes" : "tag_mode_leaves_out")
                return row
            }
            RowGroup.add(to: body, theme: theme, heading: strings("tag_modes_heading"), rows: rows)
        }
        if shown.passages.isEmpty {
            let empty = Label(theme: theme, style: .caption, text: strings("tag_passages_empty"), color: theme.palette.textSecond)
            empty.numberOfLines = 0
            if let before = body.arrangedSubviews.last { body.setCustomSpacing(CGFloat(Metrics.spaceXXL), after: before) }
            body.addArrangedSubview(empty)
        } else {
            let rows = shown.passages.map { passageRow(theme, $0) }
            RowGroup.add(to: body, theme: theme, heading: strings("tag_passages_heading"), rows: rows)
        }
        frame?.restoreScroll()
    }

    /// A passage's row: its address, and the round + or − at its end; a tap anywhere on the row
    /// puts the tag on it or takes it off.
    private func passageRow(_ theme: Theme, _ line: TagDetail.Line) -> ListRow {
        let title = TranslationNames.title(line.address, line.translationId, interfaceLanguage)
        let row = ListRow(theme: theme, clock: clock, title: title) { [weak self] in self?.change(line) }
        let art = line.tagged ? MinusIcon.of(theme.palette.accent) : PlusIcon.of(theme.palette.accent)
        let sign = ArtworkView(art, theme: theme, height: IconButton.icon)
        sign.isAccessibilityElement = false
        NSLayoutConstraint.activate([sign.widthAnchor.constraint(equalToConstant: CGFloat(IconButton.icon))])
        row.setTrailing(sign)
        row.accessibilityLabel = "\(title). \(strings(line.tagged ? "tag_passage_remove" : "tag_passage_add"))"
        return row
    }

    /// Puts the tag on `line` or takes it off, then reads the screen again.
    private func change(_ line: TagDetail.Line) {
        setTagged(tagId, line.id, !line.tagged) { [weak self] in self?.reload() }
    }
}
