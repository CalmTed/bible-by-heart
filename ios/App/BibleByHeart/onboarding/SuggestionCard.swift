import Core
import UIKit

/// A suggested passage: its `address` and, under it, the part of its text it is remembered for
/// (`…so loved the world…`), or the start of its text when no part is written. A round add
/// button at the right edge chooses it and lets it go through `onChoose`; a tap anywhere else on
/// the card opens the whole text in place, the remembered part set in bold, and another tap
/// closes it. The text comes at once or later through `showText`. A chosen card gets the
/// gradient outline and a filled button with a check.
@MainActor
final class SuggestionCard: PressControl {
    private let theme: Theme
    private let clock: FrameClock
    private let strings: Strings
    private let address: String
    private let ring: CAGradientLayer
    private let inside: CALayer
    private let column = UIStackView()
    private let body: Label
    private lazy var add = AddButton(theme: theme, clock: clock) { [weak self] in self?.onChoose() }
    private let onChoose: () -> Void

    private var remembered: RememberedPart?

    /// Whether the whole text is shown.
    private(set) var isOpen = false

    /// The card's height on its way to the new one while it opens or closes; nil at rest.
    private var growth: AnimatedValue?
    private var held: NSLayoutConstraint?

    init(
        theme: Theme,
        clock: FrameClock,
        strings: Strings,
        address: String,
        text: SuggestionText?,
        onChoose: @escaping () -> Void
    ) {
        self.theme = theme
        self.clock = clock
        self.strings = strings
        self.address = address
        self.onChoose = onChoose
        let outline = theme.gradientOutline(radius: Metrics.corner)
        ring = outline.ring
        inside = outline.inside
        body = Label(theme: theme, style: .scriptureCard, color: theme.palette.textSecond)
        // A tap on the card opens it; the card is there to be told only once it is made.
        let relay = Relay()
        super.init(clock: clock, onPress: { relay.run() })
        relay.run = { [weak self] in self?.toggleOpen() }
        layer.cornerRadius = CGFloat(Metrics.corner)
        layer.cornerCurve = .continuous
        layer.addSublayer(ring)

        body.lineBreakMode = .byTruncatingTail
        body.isHidden = true
        column.axis = .vertical
        column.spacing = CGFloat(Metrics.spaceXS)
        column.addArrangedSubview(Label(theme: theme, style: .address, text: address))
        column.addArrangedSubview(body)
        // Touches on the words open the card; VoiceOver reads them as one, the card's own action.
        column.isUserInteractionEnabled = false
        column.isAccessibilityElement = true
        column.accessibilityTraits = .button
        isAccessibilityElement = false

        let row = UIStackView(arrangedSubviews: [column, add])
        row.axis = .horizontal
        row.alignment = .center
        row.isUserInteractionEnabled = true
        row.translatesAutoresizingMaskIntoConstraints = false
        addSubview(row)
        let edge = CGFloat(Metrics.spaceL)
        let bottom = row.bottomAnchor.constraint(equalTo: bottomAnchor, constant: -edge)
        // While the card grows or shrinks, its words may stand past its edge for a moment.
        bottom.priority = .defaultHigh
        NSLayoutConstraint.activate([
            row.topAnchor.constraint(equalTo: topAnchor, constant: edge),
            bottom,
            row.leadingAnchor.constraint(equalTo: leadingAnchor, constant: edge),
            row.trailingAnchor.constraint(equalTo: trailingAnchor, constant: -CGFloat(Metrics.spaceXS)),
            add.widthAnchor.constraint(equalToConstant: CGFloat(IconButton.size)),
            add.heightAnchor.constraint(equalToConstant: CGFloat(IconButton.size)),
        ])
        clipsToBounds = true
        if let text { setText(text) }
        paint()
        describe()
    }

    required init?(coder: NSCoder) { nil }

    override var isSelected: Bool {
        didSet { if isSelected != oldValue { paint() } }
    }

    /// Puts `text` under the address, fading in on the gentle spring; a card that has text keeps it.
    func showText(_ text: SuggestionText) {
        guard remembered == nil else { return }
        setText(text)
        body.alpha = 0
        // The clock holds a moving value only weakly: the value holds itself until it settles.
        let fading = AnimatedValue(clock: clock, initial: 0, threshold: 0.001) { [weak body] at in
            body?.alpha = CGFloat(min(max(at, 0), 1))
        }
        fading.animateTo(1, spring: Motion.gentle) { _ = fading }
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        ring.frame = bounds
        let outline = CGFloat(Metrics.outline)
        inside.frame = bounds.insetBy(dx: outline, dy: outline)
        CATransaction.commit()
    }

    private func setText(_ text: SuggestionText) {
        remembered = RememberedPart(text.text, text.part)
        body.isHidden = false
        fillBody()
    }

    private func fillBody() {
        guard let remembered else { return }
        if isOpen {
            body.attributedText = marked(remembered)
            body.numberOfLines = 0
        } else {
            body.show(remembered.short)
            body.numberOfLines = remembered.isFound ? 0 : Self.closedLines
        }
        describe()
    }

    /// The whole text, the remembered part in bold and in the main text color.
    private func marked(_ remembered: RememberedPart) -> NSAttributedString {
        let whole = NSMutableAttributedString(
            attributedString: theme.text(remembered.whole, .scriptureCard, color: theme.palette.textSecond))
        if remembered.isFound {
            let range = NSRange(location: remembered.start, length: remembered.end - remembered.start)
            let size = theme.font(.scriptureCard).pointSize
            whole.addAttributes(
                [
                    .font: UIFontMetrics.default.scaledFont(for: .systemFont(ofSize: size, weight: .bold)),
                    .foregroundColor: theme.color(theme.palette.text),
                ],
                range: range
            )
        }
        return whole
    }

    /// Opens or closes the whole text. The card grows or shrinks to its new height on the move
    /// spring, from wherever it is, so a quick second tap turns it back mid-way.
    private func toggleOpen() {
        guard remembered != nil, isOpen || opensFurther() else { return }
        let from = bounds.height
        isOpen.toggle()
        fillBody()
        guard window != nil, from > 0 else { return }
        // Measured free of the height it is held at, so a second tap mid-way finds the new end.
        held?.isActive = false
        let to = systemLayoutSizeFitting(
            CGSize(width: bounds.width, height: 0),
            withHorizontalFittingPriority: .required,
            verticalFittingPriority: .fittingSizeLevel
        ).height
        // Held at its height until the spring moves it, so no layout shows the end at once.
        let height = held ?? heightAnchor.constraint(equalToConstant: from)
        height.constant = from
        height.isActive = true
        held = height
        let grow =
            growth
            ?? {
                let low = min(from, to)
                let high = max(from, to)
                let grow = AnimatedValue(clock: clock, initial: Float(from), threshold: 0.5) { [weak self] at in
                    guard let self, let held = self.held else { return }
                    held.constant = min(max(CGFloat(at), low), high)
                }
                growth = grow
                return grow
            }()
        grow.animateTo(Float(to), spring: Motion.move) { [weak self] in
            self?.growth = nil
            self?.held?.isActive = false
            self?.held = nil
        }
    }

    /// Whether opening shows more than the closed card does.
    private func opensFurther() -> Bool {
        guard let remembered else { return false }
        if remembered.short != remembered.whole { return true }
        guard let text = body.attributedText, body.bounds.width > 0 else { return false }
        let whole = text.boundingRect(
            with: CGSize(width: body.bounds.width, height: .greatestFiniteMagnitude),
            options: [.usesLineFragmentOrigin, .usesFontLeading],
            context: nil
        )
        return ceil(whole.height) > body.bounds.height + 1
    }

    /// What VoiceOver reads for the words, and what tapping them does.
    private func describe() {
        column.accessibilityLabel = [address, remembered.map { isOpen ? $0.whole : $0.short }].compactMap { $0 }.joined(separator: ". ")
        column.accessibilityHint = remembered == nil ? nil : strings(isOpen ? "onboarding_card_close" : "onboarding_card_open")
        add.accessibilityLabel = strings.format("onboarding_choose", address)
    }

    /// A chosen card shows the gradient ring around its surface; any other is the surface alone.
    private func paint() {
        ring.isHidden = !isSelected
        layer.backgroundColor = theme.color(theme.palette.surface).cgColor
        add.paint(chosen: isSelected)
    }

    /// How many lines of the text's start a closed card shows when no remembered part is written.
    private static let closedLines = 2
}

/// Runs what it is set to run, for a closure handed on before its owner exists.
@MainActor
private final class Relay {
    var run: () -> Void = {}
}

/// The round button that chooses a suggested passage: a gradient ring with a plus, or, once
/// chosen, a gradient disc with a check. It sits in a touch target of the platform's minimum.
@MainActor
private final class AddButton: PressControl {
    private let theme: Theme
    private let disc: CAGradientLayer
    private let inside = CALayer()
    private let plus: ArtworkView
    private let check: ArtworkView

    init(theme: Theme, clock: FrameClock, onPress: @escaping () -> Void) {
        self.theme = theme
        disc = theme.gradient(radius: Self.button / 2)
        plus = ArtworkView(PlusIcon.of(theme.palette.accent), theme: theme, height: Self.icon)
        check = ArtworkView(CheckIcon.of(theme.palette.onAccent), theme: theme, height: Self.icon)
        super.init(clock: clock, onPress: onPress)
        theme.rounded(inside, color: theme.palette.surface, radius: Self.button / 2 - Metrics.outline)
        disc.addSublayer(inside)
        layer.addSublayer(disc)
        for icon in [plus, check] {
            icon.isUserInteractionEnabled = false
            icon.translatesAutoresizingMaskIntoConstraints = false
            addSubview(icon)
            NSLayoutConstraint.activate([
                icon.centerXAnchor.constraint(equalTo: centerXAnchor),
                icon.centerYAnchor.constraint(equalTo: centerYAnchor),
                icon.widthAnchor.constraint(equalToConstant: CGFloat(Self.icon)),
                icon.heightAnchor.constraint(equalToConstant: CGFloat(Self.icon)),
            ])
        }
    }

    required init?(coder: NSCoder) { nil }

    override func layoutSubviews() {
        super.layoutSubviews()
        let size = CGFloat(Self.button)
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        disc.frame = CGRect(x: (bounds.width - size) / 2, y: (bounds.height - size) / 2, width: size, height: size)
        let outline = CGFloat(Metrics.outline)
        inside.frame = disc.bounds.insetBy(dx: outline, dy: outline)
        CATransaction.commit()
    }

    func paint(chosen: Bool) {
        plus.isHidden = chosen
        check.isHidden = !chosen
        inside.isHidden = chosen
        accessibilityTraits = chosen ? [.button, .selected] : .button
    }

    /// The round's size, in points.
    private static let button: Float = 36

    /// Its icon's size, in points.
    private static let icon: Float = 20
}
