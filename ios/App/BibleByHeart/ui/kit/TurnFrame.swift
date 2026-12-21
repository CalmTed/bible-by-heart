import Core
import UIKit

/// A screen's own view where a sideways drag anywhere turns between items through `turn`, while
/// its children still scroll up and down and take taps until the drag starts. The back swipe from
/// the screen's edge goes first. It tells `onShown` each time it comes into a window, and while there each time its data changes (`ShownData`).
@MainActor
final class TurnFrame: UIView, UIGestureRecognizerDelegate {
    var turn: SideTurn?
    var onShown: () -> Void = {}
    private let shown = ShownData()
    private let pan = UIPanGestureRecognizer()

    init() {
        super.init(frame: .zero)
        pan.delegate = self
        pan.addTarget(self, action: #selector(drag(_:)))
        addGestureRecognizer(pan)
    }

    required init?(coder: NSCoder) { nil }

    override func didMoveToWindow() {
        super.didMoveToWindow()
        shown.moved(self) { [weak self] in self?.onShown() }
    }

    @objc private func drag(_ recognizer: UIPanGestureRecognizer) {
        guard let turn else { return }
        switch recognizer.state {
        case .began: turn.began()
        case .changed: turn.dragged(Float(recognizer.translation(in: self).x))
        case .ended: turn.released(Float(recognizer.velocity(in: self).x))
        case .cancelled, .failed: turn.released(0)
        default: break
        }
    }

    /// Only a drag more sideways than up or down turns.
    override func gestureRecognizerShouldBegin(_ recognizer: UIGestureRecognizer) -> Bool {
        guard recognizer === pan else { return super.gestureRecognizerShouldBegin(recognizer) }
        let velocity = pan.velocity(in: self)
        return turn != nil && abs(velocity.x) > abs(velocity.y)
    }

    func gestureRecognizer(_ recognizer: UIGestureRecognizer, shouldRequireFailureOf other: UIGestureRecognizer) -> Bool {
        recognizer === pan && other is UIScreenEdgePanGestureRecognizer
    }

    func gestureRecognizer(_ recognizer: UIGestureRecognizer, shouldBeRequiredToFailBy other: UIGestureRecognizer) -> Bool {
        recognizer === pan && other.view is UIScrollView && other.view?.isDescendant(of: self) == true
    }
}
