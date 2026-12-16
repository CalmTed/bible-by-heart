import Core
import UIKit

/// A row whose `content` a finger drags sideways to uncover an action behind it: dragged right,
/// the left action; dragged left, the right one. The content follows the finger one to one up to
/// the action's width and resists beyond it; on release it settles open or closed on the move
/// spring (see `SwipeReveal`), and the action comes out of the dark as it is uncovered.
///
/// A tap on the action runs it and closes the row. A tap on the content of an open row only
/// closes it. `content` keeps its own taps and long presses while the row is closed. VoiceOver
/// offers both actions on the content as its own.
@MainActor
final class SwipeRow: UIView {
    let content: UIView
    private let left: SwipeAction
    private let right: SwipeAction

    /// Where the finger has taken the content, before the resistance past an action's width.
    private lazy var offset = AnimatedValue(clock: clock, initial: 0, threshold: 0.5) { [weak self] raw in
        self?.show(raw)
    }

    /// Where the content was when the finger started dragging it.
    private var dragStart: Float = 0
    private let clock: FrameClock
    private lazy var closeTap = UITapGestureRecognizer(target: self, action: #selector(close))

    init(theme: Theme, clock: FrameClock, content: UIView) {
        self.content = content
        self.clock = clock
        left = SwipeAction(theme: theme, clock: clock, leading: true)
        right = SwipeAction(theme: theme, clock: clock, leading: false)
        super.init(frame: .zero)
        // The content slides past the row's edges, up to the screen's.
        clipsToBounds = false
        for part in [left, right, content] {
            part.translatesAutoresizingMaskIntoConstraints = false
            addSubview(part)
        }
        NSLayoutConstraint.activate([
            content.topAnchor.constraint(equalTo: topAnchor),
            content.bottomAnchor.constraint(equalTo: bottomAnchor),
            content.leadingAnchor.constraint(equalTo: leadingAnchor),
            content.trailingAnchor.constraint(equalTo: trailingAnchor),
            left.leadingAnchor.constraint(equalTo: leadingAnchor),
            left.topAnchor.constraint(equalTo: topAnchor),
            left.bottomAnchor.constraint(equalTo: bottomAnchor),
            right.trailingAnchor.constraint(equalTo: trailingAnchor),
            right.topAnchor.constraint(equalTo: topAnchor),
            right.bottomAnchor.constraint(equalTo: bottomAnchor),
        ])
        left.close = { [weak self] in self?.close() }
        right.close = { [weak self] in self?.close() }
        let drag = UIPanGestureRecognizer(target: self, action: #selector(dragged(_:)))
        addGestureRecognizer(drag)
        closeTap.isEnabled = false
        addGestureRecognizer(closeTap)
        show(0)
    }

    required init?(coder: NSCoder) { nil }

    /// The action behind the left of the row, as a `kind` button named `label`.
    func setLeftAction(_ label: String, kind: ButtonKind, run: @escaping () -> Void) {
        left.set(label, kind: kind, run: run)
        describeActions()
    }

    /// The action behind the right of the row, as a `kind` button named `label`.
    func setRightAction(_ label: String, kind: ButtonKind, run: @escaping () -> Void) {
        right.set(label, kind: kind, run: run)
        describeActions()
    }

    /// Whether an action is uncovered or being uncovered.
    var isOpen: Bool { offset.target != 0 || offset.value != 0 }

    /// Slides the content back over the actions.
    @objc func close() {
        offset.animateTo(0, spring: Motion.move)
    }

    /// Puts the content back over the actions at once, for a row shown again for something else.
    func closeNow() {
        offset.snapTo(0)
    }

    @objc private func dragged(_ drag: UIPanGestureRecognizer) {
        switch drag.state {
        case .began:
            offset.stop()
            dragStart = offset.value
        case .changed:
            offset.snapTo(dragStart + Float(drag.translation(in: self).x))
        case .ended, .cancelled, .failed:
            let velocity = Float(drag.velocity(in: self).x)
            let leftWidth = Float(left.bounds.width)
            let rightWidth = Float(right.bounds.width)
            let at = SwipeReveal.visible(offset.value, leftWidth: leftWidth, rightWidth: rightWidth)
            let to = SwipeReveal.settle(at, velocity: velocity, leftWidth: leftWidth, rightWidth: rightWidth)
            offset.animateTo(to, spring: Motion.move, startVelocity: velocity)
        default:
            break
        }
    }

    /// Only a drag more sideways than up or down moves the row; the list scrolls on the others.
    override func gestureRecognizerShouldBegin(_ gestureRecognizer: UIGestureRecognizer) -> Bool {
        guard let drag = gestureRecognizer as? UIPanGestureRecognizer, drag.view === self else {
            return super.gestureRecognizerShouldBegin(gestureRecognizer)
        }
        let velocity = drag.velocity(in: self)
        return abs(velocity.x) > abs(velocity.y)
    }

    private func show(_ raw: Float) {
        let leftWidth = Float(left.bounds.width)
        let rightWidth = Float(right.bounds.width)
        let moved = SwipeReveal.visible(raw, leftWidth: leftWidth, rightWidth: rightWidth)
        content.transform = CGAffineTransform(translationX: CGFloat(moved), y: 0)
        left.reveal(leftWidth > 0 ? min(max(moved / leftWidth, 0), 1) : 0)
        right.reveal(rightWidth > 0 ? min(max(-moved / rightWidth, 0), 1) : 0)
        // On an open row the content's taps only close it.
        let open = raw != 0
        content.isUserInteractionEnabled = !open
        closeTap.isEnabled = open
    }

    /// The actions as VoiceOver offers them on the content, which it cannot drag.
    private func describeActions() {
        content.accessibilityCustomActions = [left, right].compactMap { action in
            guard let label = action.label else { return nil }
            return UIAccessibilityCustomAction(name: label) { [weak action] _ in
                action?.runAction()
                return true
            }
        }
    }
}

/// One action behind a `SwipeRow`: a button at one edge, with a gap between it and the content
/// when open.
@MainActor
private final class SwipeAction: UIView {
    private let theme: Theme
    private let clock: FrameClock
    private let leading: Bool
    private var button: Button?
    private var run: () -> Void = {}
    /// Set by the row: closes it before the action runs.
    var close: () -> Void = {}

    /// The button's words; nil until the action is set.
    private(set) var label: String?

    init(theme: Theme, clock: FrameClock, leading: Bool) {
        self.theme = theme
        self.clock = clock
        self.leading = leading
        super.init(frame: .zero)
    }

    required init?(coder: NSCoder) { nil }

    func set(_ label: String, kind: ButtonKind, run: @escaping () -> Void) {
        self.run = run
        self.label = label
        if let shown = button, shown.kind == kind {
            shown.title = label
            return
        }
        button?.removeFromSuperview()
        let button = Button(theme: theme, clock: clock, kind: kind, title: label) { [weak self] in self?.runAction() }
        button.oneLine()
        self.button = button
        button.translatesAutoresizingMaskIntoConstraints = false
        addSubview(button)
        let gap = CGFloat(Metrics.spaceM)
        NSLayoutConstraint.activate([
            button.centerYAnchor.constraint(equalTo: centerYAnchor),
            button.widthAnchor.constraint(lessThanOrEqualToConstant: CGFloat(SwipeReveal.maxActionWidth)),
            leading
                ? button.leadingAnchor.constraint(equalTo: leadingAnchor)
                : button.trailingAnchor.constraint(equalTo: trailingAnchor),
            leading
                ? trailingAnchor.constraint(equalTo: button.trailingAnchor, constant: gap)
                : button.leadingAnchor.constraint(equalTo: leadingAnchor, constant: gap),
        ])
    }

    func runAction() {
        close()
        run()
    }

    /// How far the action is uncovered, from 0 to 1.
    func reveal(_ shown: Float) {
        alpha = CGFloat(shown)
        let scale = CGFloat(Motion.revealScale + (1 - Motion.revealScale) * shown)
        transform = CGAffineTransform(scaleX: scale, y: scale)
        // A hidden action takes no taps meant for the content.
        isHidden = shown <= 0
    }
}
