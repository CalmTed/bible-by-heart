import Core
import UIKit

/// A card in the middle of a dimmed screen, and above the keyboard while one is open, headed by `title`; the dialogs fill `card` below the
/// heading. A tap beside the card closes it.
///
/// `show(in:)` lays it over a view that fills the screen; it fades and grows in on the move spring
/// and takes itself away when it has faded out.
@MainActor
class Dialog: UIView {
    /// The column under the heading that a dialog fills.
    let card = UIStackView()

    /// The dialog is fading out and about to take itself away; it takes no more choices.
    private(set) var isClosing = false

    private lazy var shown = AnimatedValue(clock: clock, initial: 0, threshold: 0.002) { [weak self] at in
        guard let self else { return }
        // The spring may pass its target a little; alpha stays within its range.
        self.alpha = CGFloat(min(max(at, 0), 1))
        let scale = CGFloat(Self.hiddenScale + (1 - Self.hiddenScale) * at)
        self.card.transform = CGAffineTransform(scaleX: scale, y: scale)
    }

    private let clock: FrameClock

    /// Keeps the card above the open keyboard, while a dialog types.
    private var aboveKeyboard: NSLayoutConstraint?
    private var keyboardRoom: KeyboardRoom?

    init(theme: Theme, clock: FrameClock, title: String) {
        self.clock = clock
        super.init(frame: .zero)
        alpha = 0
        backgroundColor = theme.color(theme.palette.backdrop)
        accessibilityViewIsModal = true

        let edge = CGFloat(Metrics.screenEdge)
        card.axis = .vertical
        card.isLayoutMarginsRelativeArrangement = true
        card.directionalLayoutMargins = NSDirectionalEdgeInsets(top: edge, leading: 0, bottom: CGFloat(Metrics.spaceS), trailing: 0)
        theme.rounded(card.layer, color: theme.palette.surface, radius: Metrics.corner)
        card.clipsToBounds = true
        let heading = Label(theme: theme, style: .heading, text: title)
        heading.accessibilityTraits = .header
        card.addArrangedSubview(Self.edged(heading, bottom: Metrics.spaceS))

        card.translatesAutoresizingMaskIntoConstraints = false
        addSubview(card)
        let middle = card.centerYAnchor.constraint(equalTo: safeAreaLayoutGuide.centerYAnchor)
        middle.priority = .defaultHigh
        let above = card.bottomAnchor.constraint(lessThanOrEqualTo: safeAreaLayoutGuide.bottomAnchor, constant: -edge)
        aboveKeyboard = above
        NSLayoutConstraint.activate([
            middle,
            above,
            card.leadingAnchor.constraint(equalTo: leadingAnchor, constant: edge),
            card.trailingAnchor.constraint(equalTo: trailingAnchor, constant: -edge),
            card.topAnchor.constraint(greaterThanOrEqualTo: safeAreaLayoutGuide.topAnchor, constant: edge),
        ])
        keyboardRoom = KeyboardRoom(self) { [weak self] room in
            guard let self else { return }
            self.aboveKeyboard?.constant = -(max(room - self.safeAreaInsets.bottom, 0) + edge)
            self.layoutIfNeeded()
        }
        let tap = UITapGestureRecognizer(target: self, action: #selector(tappedBeside))
        tap.delegate = self
        addGestureRecognizer(tap)
    }

    required init?(coder: NSCoder) { nil }

    /// Shows the dialog over `host`, which fills the screen.
    func show(in host: UIView) {
        frame = host.bounds
        autoresizingMask = [.flexibleWidth, .flexibleHeight]
        host.addSubview(self)
        shown.animateTo(1, spring: Motion.move)
        UIAccessibility.post(notification: .screenChanged, argument: card)
    }

    /// Fades the dialog out and takes it away; a dialog already closing ignores taps.
    func close() {
        guard !isClosing else { return }
        isClosing = true
        shown.animateTo(0, spring: Motion.move) { [weak self] in
            self?.removeFromSuperview()
            UIAccessibility.post(notification: .screenChanged, argument: nil)
        }
    }

    override func accessibilityPerformEscape() -> Bool {
        close()
        return true
    }

    @objc private func tappedBeside() {
        close()
    }

    /// `view` with the screen's edge on both sides, `top` above it and `bottom` below.
    static func edged(_ view: UIView, top: Float = 0, bottom: Float = 0) -> UIView {
        let edge = CGFloat(Metrics.screenEdge)
        let frame = UIView()
        view.translatesAutoresizingMaskIntoConstraints = false
        frame.addSubview(view)
        NSLayoutConstraint.activate([
            view.topAnchor.constraint(equalTo: frame.topAnchor, constant: CGFloat(top)),
            view.bottomAnchor.constraint(equalTo: frame.bottomAnchor, constant: -CGFloat(bottom)),
            view.leadingAnchor.constraint(equalTo: frame.leadingAnchor, constant: edge),
            view.trailingAnchor.constraint(equalTo: frame.trailingAnchor, constant: -edge),
        ])
        return frame
    }

    /// How large the card starts before it grows to its size.
    private static let hiddenScale: Float = 0.92
}

extension Dialog: UIGestureRecognizerDelegate {
    // Only a touch beside the card closes the dialog: the card keeps its own taps.
    func gestureRecognizer(_ gestureRecognizer: UIGestureRecognizer, shouldReceive touch: UITouch) -> Bool {
        !card.bounds.contains(touch.location(in: card))
    }
}
