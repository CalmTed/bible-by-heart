import Core
import UIKit

/// A card that rises from the bottom of a dimmed screen, in thumb reach; the sheets fill `card`.
/// A tap beside the card closes it.
///
/// `show(in:)` lays it over a view that fills the screen; it rises on the move spring, its card
/// ending above the home indicator, and takes itself away when it has sunk out of sight.
@MainActor
class Sheet: UIView {
    /// The column a sheet fills, inside the screen's edges.
    let card = UIStackView()

    /// The sheet is sinking and about to take itself away; it takes no more choices.
    private(set) var isClosing = false

    private lazy var shown = AnimatedValue(clock: clock, initial: 0, threshold: 0.002) { [weak self] _ in
        self?.applyShown()
    }

    private let clock: FrameClock

    init(theme: Theme, clock: FrameClock) {
        self.clock = clock
        super.init(frame: .zero)
        alpha = 0
        backgroundColor = theme.color(theme.palette.backdrop)
        accessibilityViewIsModal = true

        card.axis = .vertical
        card.isLayoutMarginsRelativeArrangement = true
        theme.rounded(card.layer, color: theme.palette.surface, radius: Metrics.corner)
        card.layer.maskedCorners = [.layerMinXMinYCorner, .layerMaxXMinYCorner]
        card.clipsToBounds = true
        fitMargins()

        card.translatesAutoresizingMaskIntoConstraints = false
        addSubview(card)
        NSLayoutConstraint.activate([
            card.bottomAnchor.constraint(equalTo: bottomAnchor),
            card.leadingAnchor.constraint(equalTo: leadingAnchor),
            card.trailingAnchor.constraint(equalTo: trailingAnchor),
            card.topAnchor.constraint(greaterThanOrEqualTo: safeAreaLayoutGuide.topAnchor, constant: CGFloat(Metrics.screenEdge)),
        ])
        let tap = UITapGestureRecognizer(target: self, action: #selector(tappedBeside))
        tap.delegate = self
        addGestureRecognizer(tap)
    }

    required init?(coder: NSCoder) { nil }

    /// Shows the sheet over `host`, which fills the screen.
    func show(in host: UIView) {
        frame = host.bounds
        autoresizingMask = [.flexibleWidth, .flexibleHeight]
        host.addSubview(self)
        shown.animateTo(1, spring: Motion.move)
        UIAccessibility.post(notification: .screenChanged, argument: card)
    }

    /// What back does while the sheet is open: closes it, unless the sheet has steps of its own
    /// to go back through.
    func stepBack() {
        close()
    }

    /// Sinks the sheet and takes it away; a sheet already closing ignores taps.
    func close() {
        guard !isClosing else { return }
        isClosing = true
        shown.animateTo(0, spring: Motion.move) { [weak self] in
            self?.removeFromSuperview()
            UIAccessibility.post(notification: .screenChanged, argument: nil)
        }
    }

    override func accessibilityPerformEscape() -> Bool {
        stepBack()
        return true
    }

    override func safeAreaInsetsDidChange() {
        super.safeAreaInsetsDidChange()
        fitMargins()
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        applyShown()
    }

    /// The card's room inside: the screen's edges at the sides, and its content ending above the
    /// home indicator.
    private func fitMargins() {
        let edge = CGFloat(Metrics.screenEdge)
        let room = CGFloat(Metrics.spaceXXL)
        card.directionalLayoutMargins = NSDirectionalEdgeInsets(
            top: room, leading: edge, bottom: room + safeAreaInsets.bottom, trailing: edge
        )
    }

    private func applyShown() {
        let t = shown.value
        // The spring may pass its target a little; alpha stays within its range.
        alpha = CGFloat(min(max(t, 0), 1))
        card.transform = CGAffineTransform(translationX: 0, y: card.bounds.height * CGFloat(1 - t))
    }

    @objc private func tappedBeside() {
        close()
    }
}

extension Sheet: UIGestureRecognizerDelegate {
    // Only a touch beside the card closes the sheet: the card keeps its own taps.
    func gestureRecognizer(_ gestureRecognizer: UIGestureRecognizer, shouldReceive touch: UITouch) -> Bool {
        !card.bounds.contains(touch.location(in: card))
    }
}
