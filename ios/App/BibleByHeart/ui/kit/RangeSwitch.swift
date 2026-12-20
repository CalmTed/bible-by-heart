import Core
import UIKit

/// A run of side-by-side `names` in a pill, one gradient plate lying under the run from `from`
/// to `to`. Either end of the plate follows a finger that drags it sideways, the other end
/// staying at least one name away, and settles on the nearest name (`RangeRun`); the run it makes
/// goes to `onDrag`. A tap on a name goes to `onTap`. The owner decides the run and hands it back
/// with `show`.
@MainActor
final class RangeSwitch: UIView {
    private(set) var from = 0
    private(set) var to: Int

    private let theme: Theme
    private let clock: FrameClock
    private let names: [String]
    private let onTap: (Int) -> Void
    private let onDrag: (Int, Int) -> Void
    private let plate: CAGradientLayer
    private var labels: [UILabel] = []

    /// The plate's leading and trailing edges, in points.
    private lazy var start = AnimatedValue(clock: clock, initial: 0, threshold: Self.edgeThreshold) { [weak self] _ in
        self?.draw()
    }
    private lazy var end = AnimatedValue(clock: clock, initial: 0, threshold: Self.edgeThreshold) { [weak self] _ in
        self?.draw()
    }

    /// The start is the end a finger drags, or the last one dragged: the other end keeps clear of it.
    private var movingStart = false

    /// Where the dragged end was as the drag began.
    private var dragFrom: Float = 0

    private weak var drag: UIPanGestureRecognizer?

    /// The width the plate was last placed for.
    private var laidWidth: CGFloat = 0

    init(
        theme: Theme, clock: FrameClock, names: [String],
        onTap: @escaping (Int) -> Void, onDrag: @escaping (Int, Int) -> Void
    ) {
        self.theme = theme
        self.clock = clock
        self.names = names
        self.onTap = onTap
        self.onDrag = onDrag
        to = names.count - 1
        plate = theme.gradient(radius: Metrics.cornerPill)
        super.init(frame: .zero)
        theme.rounded(layer, color: theme.palette.surface, radius: Metrics.cornerPill)
        layer.addSublayer(plate)
        labels = names.enumerated().map { i, name in
            let label = UILabel()
            label.textAlignment = .center
            label.isUserInteractionEnabled = true
            label.isAccessibilityElement = true
            label.accessibilityLabel = name
            label.addGestureRecognizer(UITapGestureRecognizer(target: self, action: #selector(tapped(_:))))
            label.tag = i
            addSubview(label)
            return label
        }
        let drag = UIPanGestureRecognizer(target: self, action: #selector(dragged(_:)))
        addGestureRecognizer(drag)
        self.drag = drag
        markRun()
    }

    required init?(coder: NSCoder) { nil }

    override var intrinsicContentSize: CGSize {
        CGSize(width: UIView.noIntrinsicMetric, height: CGFloat(Self.height))
    }

    /// Moves the plate to lie under `from` to `to`, on a spring once the switch is laid out.
    func show(from: Int, to: Int) {
        precondition((0...to).contains(from) && to < names.count, "run \(from) to \(to) of \(names.count)")
        self.from = from
        self.to = to
        markRun()
        guard bounds.width > 0 else { return }
        start.animateTo(Float(from) * cell, spring: Motion.quick)
        end.animateTo(Float(to + 1) * cell, spring: Motion.quick)
    }

    private var cell: Float { RangeRun.cell(width: Float(bounds.width), count: names.count) }

    override func layoutSubviews() {
        super.layoutSubviews()
        let share = bounds.width / CGFloat(max(labels.count, 1))
        for (i, label) in labels.enumerated() {
            label.frame = CGRect(x: CGFloat(i) * share, y: 0, width: share, height: bounds.height)
        }
        if bounds.width != laidWidth {
            laidWidth = bounds.width
            start.snapTo(Float(from) * cell)
            end.snapTo(Float(to + 1) * cell)
        }
        draw()
    }

    private func edges() -> (left: Float, right: Float) {
        RangeRun.edges(start: start.value, end: end.value, movingStart: movingStart, width: Float(bounds.width), count: names.count)
    }

    private func draw() {
        guard bounds.width > 0 else { return }
        let (left, right) = edges()
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        plate.frame = CGRect(x: CGFloat(left), y: 0, width: CGFloat(right - left), height: bounds.height)
        Pill.round(layer, plate)
        CATransaction.commit()
        let p = theme.palette
        for (i, label) in labels.enumerated() {
            let covered = RangeRun.covered(i, left: left, right: right, width: Float(bounds.width), count: names.count)
            theme.style(label, names[i], .bodyStrong, color: blend(p.textSecond, p.onAccent, covered))
        }
    }

    /// Tells VoiceOver which names the run holds.
    private func markRun() {
        for (i, label) in labels.enumerated() {
            label.accessibilityTraits = (from...to).contains(i) ? [.button, .selected] : .button
        }
    }

    @objc private func tapped(_ recognizer: UITapGestureRecognizer) {
        guard let index = recognizer.view?.tag else { return }
        onTap(index)
    }

    @objc private func dragged(_ drag: UIPanGestureRecognizer) {
        let moving = movingStart ? start : end
        switch drag.state {
        case .began:
            let (left, right) = edges()
            dragFrom = movingStart ? left : right
            moving.snapTo(dragFrom)
        case .changed:
            moving.snapTo(dragFrom + Float(drag.translation(in: self).x))
        case .ended, .cancelled:
            settle(movingStart, velocity: Float(drag.velocity(in: self).x))
        default:
            break
        }
    }

    /// Settles the plate's ends on the names nearest to where the dragged one, the start when
    /// `draggedStart`, left them, and reports the run.
    private func settle(_ draggedStart: Bool, velocity: Float) {
        let (left, right) = edges()
        let run = RangeRun.settled(left: left, right: right, width: Float(bounds.width), count: names.count)
        start.snapTo(left)
        end.snapTo(right)
        from = run.from
        to = run.to
        markRun()
        start.animateTo(Float(run.from) * cell, spring: Motion.quick, startVelocity: draggedStart ? velocity : 0)
        end.animateTo(Float(run.to + 1) * cell, spring: Motion.quick, startVelocity: draggedStart ? 0 : velocity)
        onDrag(run.from, run.to)
    }

    // The scroll around the switch waits for a sideways drag to be refused before it scrolls.
    override func didMoveToWindow() {
        super.didMoveToWindow()
        guard window != nil, let drag else { return }
        var above = superview
        while let view = above, !(view is UIScrollView) { above = view.superview }
        (above as? UIScrollView)?.panGestureRecognizer.require(toFail: drag)
    }

    /// A drag starts only sideways, so the screen still scrolls under a finger moving up or down;
    /// it takes the end nearer to where the finger came down.
    override func gestureRecognizerShouldBegin(_ gestureRecognizer: UIGestureRecognizer) -> Bool {
        guard let drag = gestureRecognizer as? UIPanGestureRecognizer, drag.view === self else {
            return super.gestureRecognizerShouldBegin(gestureRecognizer)
        }
        let velocity = drag.velocity(in: self)
        guard abs(velocity.x) > abs(velocity.y) else { return false }
        let down = Float(drag.location(in: self).x - drag.translation(in: self).x)
        let (left, right) = edges()
        movingStart = abs(down - left) < abs(down - right)
        return true
    }

    private static let height: Float = 44

    /// Half a point: the smallest move of an edge worth drawing.
    private static let edgeThreshold: Float = 0.5
}
