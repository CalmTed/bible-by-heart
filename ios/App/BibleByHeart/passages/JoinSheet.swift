import Core
import UIKit

/// Joins another passage into the passage `firstTitle` names, as `PassageJoin` does: the
/// `choices` as rows, then, for the one picked, what they become and one question; Join closes
/// the sheet and hands its id to `onJoin`. Back from the question goes back to the rows.
@MainActor
final class JoinSheet: Sheet {
    /// A passage to join with: its `title`, the start of its text as `preview`
    /// (`PassageJoin.preview`), and the title of the passage the two become.
    struct Choice {
        let id: String
        let title: String
        let preview: String
        let joinedTitle: String
    }

    private let theme: Theme
    private let clock: FrameClock
    private let strings: Strings
    private let firstTitle: String
    private let choices: [Choice]
    private let onJoin: (String) -> Void

    /// The choice asked about, nil while the rows show.
    private(set) var asked: Choice?

    init(
        theme: Theme, clock: FrameClock, strings: Strings, firstTitle: String, choices: [Choice],
        onJoin: @escaping (String) -> Void
    ) {
        self.theme = theme
        self.clock = clock
        self.strings = strings
        self.firstTitle = firstTitle
        self.choices = choices
        self.onJoin = onJoin
        super.init(theme: theme, clock: clock)
        showRows()
    }

    required init?(coder: NSCoder) { nil }

    override func stepBack() {
        if asked != nil { showRows() } else { close() }
    }

    private func showRows() {
        asked = nil
        clear()
        add(heading(strings.format("passage_join_title", firstTitle)), gap: 0)
        let rows = UIStackView()
        rows.axis = .vertical
        for choice in choices {
            let row = ListRow(theme: theme, clock: clock, title: choice.title) { [weak self] in self?.ask(choice) }
            row.subtitle = choice.preview.isEmpty ? nil : choice.preview
            rows.addArrangedSubview(row)
        }
        // The rows reach to the card's edges, as in a list, while the heading keeps the card's margins.
        let edge = CGFloat(Metrics.screenEdge)
        add(Inset.frame(CappedScrollView(content: rows), leading: -edge, trailing: -edge), gap: Metrics.spaceM)
    }

    /// What joining `choice` makes, and the question.
    func ask(_ choice: Choice) {
        guard !isClosing else { return }
        asked = choice
        clear()
        add(heading(strings.format("passage_join_question", choice.title)), gap: 0)
        let lines = [
            strings.format("passage_join_becomes", choice.joinedTitle),
            strings.format("passage_join_archived", firstTitle, choice.title),
        ]
        for line in lines {
            add(Label(theme: theme, style: .body, text: line, color: theme.palette.textSecond), gap: Metrics.spaceS)
        }
        add(
            Button(theme: theme, clock: clock, title: strings("passage_join_confirm")) { [weak self] in self?.join(choice) },
            gap: Metrics.spaceXL)
        add(
            Button(theme: theme, clock: clock, kind: .secondary, title: strings("dialog_cancel")) { [weak self] in self?.close() },
            gap: Metrics.spaceS)
        UIAccessibility.post(notification: .screenChanged, argument: card)
    }

    private func join(_ choice: Choice) {
        guard !isClosing else { return }
        close()
        onJoin(choice.id)
    }

    private func heading(_ text: String) -> Label {
        let label = Label(theme: theme, style: .heading, text: text)
        label.accessibilityTraits = .header
        return label
    }

    private func clear() {
        for view in card.arrangedSubviews {
            card.removeArrangedSubview(view)
            view.removeFromSuperview()
        }
    }

    /// Adds `view` to the card, `gap` points below the view before it.
    private func add(_ view: UIView, gap: Float) {
        if let last = card.arrangedSubviews.last { card.setCustomSpacing(CGFloat(gap), after: last) }
        card.addArrangedSubview(view)
    }
}
