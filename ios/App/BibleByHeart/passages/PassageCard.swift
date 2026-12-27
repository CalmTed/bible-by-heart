import Core
import UIKit

/// One saved passage in the passage list: its address with the value the list is sorted by
/// beside it, and its text under it on one line, or whole when the person asked for it. A card
/// is shown again for another passage through `show`, so the list reuses the cards that scroll
/// out of sight. When the person opens or closes the whole text, the card grows or shrinks to its
/// new height on the move spring, telling `onResize` on every step so the list makes room; the
/// text stays whole while it shrinks and is cut to one line at the end.
///
/// A tap runs `onOpen` and a long press `onLongPress`, each with the passage shown.
@MainActor
final class PassageCard: PressControl {
    private let theme: Theme
    private let strings: Strings
    private let clock: FrameClock
    private let title: Label
    private let sortValue: Label
    private let text: Label
    private let dates: DateFormatter

    /// The height the card shows while it grows or shrinks; nil when it takes its own height.
    private var shownHeight: AnimatedValue?
    private var held: NSLayoutConstraint?

    /// The passage the card shows; nil until `show` is called.
    private(set) var passage: ListedPassage?

    var onOpen: (ListedPassage) -> Void = { _ in }
    var onLongPress: (ListedPassage) -> Void = { _ in }
    var onResize: () -> Void = {}

    init(theme: Theme, clock: FrameClock, strings: Strings) {
        self.theme = theme
        self.strings = strings
        self.clock = clock
        title = Label(theme: theme, style: .bodyStrong, color: theme.palette.accent)
        sortValue = Label(theme: theme, style: .caption, color: theme.palette.textSecond)
        text = Label(theme: theme, style: .scripture)
        dates = DateFormatter()
        dates.locale = strings.locale
        dates.dateStyle = .medium
        dates.timeStyle = .none
        // A tap on the card opens it; the card is there to be told only once it is made.
        let relay = CardRelay()
        super.init(clock: clock, onPress: { relay.run() })
        relay.run = { [weak self] in
            guard let self, let passage = self.passage else { return }
            self.onOpen(passage)
        }
        theme.rounded(layer, color: theme.palette.surface, radius: Metrics.corner)
        clipsToBounds = true
        sortValue.numberOfLines = 1
        sortValue.setContentHuggingPriority(.required, for: .horizontal)
        sortValue.setContentCompressionResistancePriority(.required, for: .horizontal)
        text.lineBreakMode = .byTruncatingTail

        let heading = UIStackView(arrangedSubviews: [title, sortValue])
        heading.axis = .horizontal
        heading.alignment = .center
        heading.spacing = CGFloat(Metrics.spaceS)
        let column = UIStackView(arrangedSubviews: [heading, text])
        column.axis = .vertical
        column.spacing = CGFloat(Metrics.spaceXS)
        column.isUserInteractionEnabled = false
        column.translatesAutoresizingMaskIntoConstraints = false
        addSubview(column)
        let edge = CGFloat(Metrics.spaceL)
        let bottom = column.bottomAnchor.constraint(equalTo: bottomAnchor, constant: -edge)
        // While the card grows or shrinks, its words may stand past its edge for a moment.
        bottom.priority = .defaultHigh
        NSLayoutConstraint.activate([
            column.topAnchor.constraint(equalTo: topAnchor, constant: edge),
            bottom,
            column.leadingAnchor.constraint(equalTo: leadingAnchor, constant: edge),
            column.trailingAnchor.constraint(equalTo: trailingAnchor, constant: -edge),
        ])
        addGestureRecognizer(UILongPressGestureRecognizer(target: self, action: #selector(pressedLong(_:))))
    }

    required init?(coder: NSCoder) { nil }

    /// Shows `passage`, with the value of it that the list is sorted by in `order`.
    func show(_ passage: ListedPassage, order: PassageOrder) {
        let shown = self.passage
        self.passage = passage
        let named = EsvCredit.named(passage.title, passage.translationId)
        title.show(named)
        let value = sortValueOf(passage, order)
        sortValue.show(value ?? "")
        sortValue.isHidden = value == nil
        text.show(passage.text)
        text.isHidden = passage.text.isEmpty
        accessibilityLabel = [named, value, passage.text.isEmpty ? nil : passage.text].compactMap { $0 }.joined(separator: ". ")
        let same = shown?.id == passage.id
        if same && shown?.wholeText != passage.wholeText && window != nil && bounds.height > 0 {
            resize(whole: passage.wholeText)
        } else if !(same && shownHeight != nil) {
            settle(whole: passage.wholeText)
        }
    }

    @objc private func pressedLong(_ press: UILongPressGestureRecognizer) {
        guard press.state == .began, let passage else { return }
        onLongPress(passage)
    }

    /// Shows the whole text or one line of it at once.
    private func settle(whole: Bool) {
        shownHeight?.stop()
        shownHeight = nil
        held?.isActive = false
        held = nil
        text.numberOfLines = whole ? 0 : 1
    }

    /// Grows or shrinks the card from its height now to the one it takes with the `whole` text or one line.
    private func resize(whole: Bool) {
        let from = CGFloat(shownHeight?.value ?? Float(bounds.height))
        // Measured free of the height it is held at, so a second long press mid-way finds the new end.
        held?.isActive = false
        text.numberOfLines = whole ? 0 : 1
        let to = systemLayoutSizeFitting(
            CGSize(width: bounds.width, height: 0),
            withHorizontalFittingPriority: .required,
            verticalFittingPriority: .fittingSizeLevel
        ).height
        text.numberOfLines = 0
        // Held at its height until the spring moves it, so no layout shows the end at once.
        let height = held ?? heightAnchor.constraint(equalToConstant: from)
        height.constant = from
        height.isActive = true
        held = height
        let value =
            shownHeight
            ?? AnimatedValue(clock: clock, initial: Float(from), threshold: 0.5) { [weak self] at in
                guard let self, let held = self.held else { return }
                held.constant = CGFloat(at)
                self.onResize()
            }
        shownHeight = value
        value.animateTo(Float(to), spring: Motion.move) { [weak self] in
            self?.settle(whole: whole)
            self?.onResize()
        }
    }

    /// What the card shows of `passage` for `order`; nil for the address, which the card already shows.
    private func sortValueOf(_ passage: ListedPassage, _ order: PassageOrder) -> String? {
        switch order {
        case .address: nil
        case .level: strings.format("passage_list_level", passage.level.number)
        case .maxLevel: strings.format("passage_list_max_level", passage.maxLevel.number)
        case .recentlyCreated: date(passage.createdAt)
        case .oldestTrained: passage.trained.map { date($0.day.start(in: .current)) } ?? strings("passage_list_never_trained")
        }
    }

    private func date(_ at: Int64) -> String {
        dates.string(from: Date(timeIntervalSince1970: TimeInterval(at) / 1000))
    }
}

/// Runs what it is set to run, for a closure handed on before its owner exists.
@MainActor
private final class CardRelay {
    var run: () -> Void = {}
}
