import Core
import UIKit

/// A part of a page that opens and closes in its place: it grows from nothing to the height of
/// `content` with `above` points over it and `below` under it, or shrinks away, on the move
/// spring, and what is below follows. Closed, it takes no room and is hidden. Turned back on the
/// way, it bends back.
///
/// It moves only on a page the person already sees, and unless the phone reduces motion; a page
/// being built shows it open or closed at once, and one coming back moves it once it is at rest.
@MainActor
final class Fold: UIView {
    let content: UIView
    /// Tells a page that places its parts by hand to lay out again.
    var onMove: () -> Void = {}

    /// Whether it is open or opening.
    private(set) var isOpen: Bool

    /// The share of its height it takes.
    var shown: CGFloat { CGFloat(max(share.value, 0)) }

    private let share: AnimatedValue
    private var arrival: Arrival

    /// As high as the content with the room around it, whatever the share shown.
    private let whole = UILayoutGuide()
    private var height: NSLayoutConstraint?

    init(clock: FrameClock, content: UIView, above: Float = 0, below: Float = 0, open: Bool = true) {
        self.content = content
        isOpen = open
        arrival = Arrival(nowNanos: clock.nowNanos)
        weak var fold: Fold?
        share = AnimatedValue(clock: clock, initial: open ? 1 : 0, threshold: 0.002) { fold?.take($0) }
        super.init(frame: .zero)
        fold = self
        clipsToBounds = true
        content.translatesAutoresizingMaskIntoConstraints = false
        addSubview(content)
        addLayoutGuide(whole)
        NSLayoutConstraint.activate([
            whole.topAnchor.constraint(equalTo: topAnchor),
            whole.leadingAnchor.constraint(equalTo: leadingAnchor),
            whole.trailingAnchor.constraint(equalTo: trailingAnchor),
            content.topAnchor.constraint(equalTo: whole.topAnchor, constant: CGFloat(above)),
            content.bottomAnchor.constraint(equalTo: whole.bottomAnchor, constant: -CGFloat(below)),
            content.leadingAnchor.constraint(equalTo: whole.leadingAnchor),
            content.trailingAnchor.constraint(equalTo: whole.trailingAnchor),
        ])
        take(open ? 1 : 0)
        isHidden = !open
        accessibilityElementsHidden = !open
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) { nil }

    override func didMoveToWindow() {
        super.didMoveToWindow()
        if window != nil { arrival.arrived() }
    }

    /// Opens or closes it, at once when `still`, else after `wait` milliseconds, by itself once a
    /// page coming back is at rest; `onEnd` runs once it is wholly open or closed.
    func show(_ open: Bool, still: Bool = false, wait: Int64? = nil, onEnd: @escaping () -> Void = {}) {
        let moves = !still && superview?.window != nil && Entrance.moves
        if open == isOpen && (moves || !share.isAnimating) { return }
        isOpen = open
        // What is closing is out of reach already, for a finger and for VoiceOver.
        isUserInteractionEnabled = open
        accessibilityElementsHidden = !open
        if open { isHidden = false }
        let end = { [weak self] in
            if !open { self?.isHidden = true }
            onEnd()
        }
        if moves {
            let go: @MainActor () -> Void = { [weak self] in
                guard let self, isOpen == open else { return }
                share.animateTo(open ? 1 : 0, spring: Motion.move, onEnd: end)
            }
            let wait = wait ?? arrival.waitMs
            if wait == 0 { go() } else { Later.run(afterMs: wait, go) }
        } else {
            share.snapTo(open ? 1 : 0)
            end()
        }
    }

    private func take(_ share: Float) {
        alpha = CGFloat(min(max(share, 0), 1))
        height?.isActive = false
        // A part closed by the stack that holds it has no height, so this one gives way.
        let height = heightAnchor.constraint(equalTo: whole.heightAnchor, multiplier: CGFloat(max(share, Self.least)))
        height.priority = .init(999)
        height.isActive = true
        self.height = height
        onMove()
    }

    /// The least share a constraint can tell.
    private static let least: Float = 0.0001
}
