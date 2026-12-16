import Core
import UIKit

/// How far a session has come, in the middle of the training screen's row. Up to
/// `Core.TrainingProgress.mostDots` tests it is one dot per test: the done ones filled with the
/// gradient, the current one a wide outlined pill, the rest empty. While a done test is looked
/// back at, it alone is wide, a filled pill, and the current one shrinks to an outlined dot. A tap
/// on a dot runs `onDot` with its index. Past that many tests it is a thin bar that fills a little
/// faster at the start and slower later. It marks no wrong answers and shows no numbers. A dot
/// that becomes wide or narrow eases between its sizes on a spring, so the pill moves on from test
/// to test instead of jumping.
@MainActor
final class TrainingProgress: UIView {
    private let theme: Theme
    private let clock: FrameClock
    private let strings: Strings
    private let onDot: (Int) -> Void

    private var done = 0
    private var total = 0
    private var looking: Int?

    /// How much of the bar is filled, from 0 to 1.
    private lazy var fill = AnimatedValue(clock: clock, initial: 0, threshold: 0.001) { [weak self] _ in self?.setNeedsLayout() }

    /// How wide each dot is, from 0 (a dot) to 1 (the wide pill).
    private var wideness: [AnimatedValue] = []

    /// The dots as layers, each a gradient ring around an inside that hides when it is filled.
    private var dots: [(ring: CAGradientLayer, inside: CALayer)] = []
    private let barTrack = CALayer()
    private let barFill: CAGradientLayer

    /// Where the dots stand along the row for the last layout, to find the one tapped.
    private var dotLefts: [Double] = []
    private var dotWidths: [Double] = []

    init(theme: Theme, clock: FrameClock, strings: Strings, onDot: @escaping (Int) -> Void) {
        self.theme = theme
        self.clock = clock
        self.strings = strings
        self.onDot = onDot
        barFill = theme.gradient(radius: Self.bar / 2)
        super.init(frame: .zero)
        theme.rounded(barTrack, color: theme.palette.emptyMark, radius: Self.bar / 2)
        layer.addSublayer(barTrack)
        layer.addSublayer(barFill)
        isAccessibilityElement = true
        accessibilityTraits = .button
        addGestureRecognizer(UITapGestureRecognizer(target: self, action: #selector(tapped(_:))))
    }

    required init?(coder: NSCoder) { nil }

    /// Shows `done` tests of `total` done, the next one current, and the done test `looking` back at, if any.
    func show(done: Int, total: Int, looking: Int? = nil) {
        guard done != self.done || total != self.total || looking != self.looking else { return }
        let first = self.total == 0
        self.done = done
        self.total = total
        self.looking = looking
        accessibilityLabel = strings.format("training_progress", min((looking ?? done) + 1, total), total)
        let target = Float(Core.TrainingProgress.barFill(done, total))
        let now = first || window == nil
        if now { fill.snapTo(target) } else { fill.animateTo(target, spring: Motion.move) }
        let count = total > Core.TrainingProgress.mostDots ? 0 : total
        if wideness.count != count {
            for value in wideness.dropFirst(count) { value.stop() }
            wideness = (0..<count).map { i in
                i < wideness.count
                    ? wideness[i] : AnimatedValue(clock: clock, initial: 0, threshold: 0.01) { [weak self] _ in self?.setNeedsLayout() }
            }
            for dot in dots { dot.ring.removeFromSuperlayer() }
            dots = (0..<count).map { _ in
                let outline = theme.gradientOutline(radius: Self.pill)
                layer.addSublayer(outline.ring)
                return outline
            }
        }
        let wide = Core.TrainingProgress.wideDot(done: done, looking: looking)
        for (i, value) in wideness.enumerated() {
            let to: Float = i == wide ? 1 : 0
            if now { value.snapTo(to) } else if value.target != to { value.animateTo(to, spring: Motion.quick) }
        }
        setNeedsLayout()
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        let bar = total > Core.TrainingProgress.mostDots
        barTrack.isHidden = !bar || total == 0
        barFill.isHidden = barTrack.isHidden
        if bar { layoutBar() } else { layoutDots() }
        CATransaction.commit()
    }

    private func layoutBar() {
        let h = CGFloat(Self.bar)
        let top = (bounds.height - h) / 2
        barTrack.frame = CGRect(x: 0, y: top, width: bounds.width, height: h)
        let filled = CGFloat(min(max(fill.value, 0), 1)) * bounds.width
        barFill.isHidden = filled <= 0
        // Never narrower than its own height, so the rounded ends keep their shape.
        barFill.frame = CGRect(x: 0, y: top, width: max(filled, h), height: h)
    }

    private func layoutDots() {
        let dot = Int(Self.dot)
        let gap = CGFloat(Self.gap)
        let shares = (0..<total).map { i in Double(max(i < wideness.count ? wideness[i].value : 0, 0)) }
        let widths = shares.map { CGFloat(Core.TrainingProgress.between(dot, Int(Self.currentWidth), $0)) }
        var left = (bounds.width - (widths.reduce(0, +) + CGFloat(max(total - 1, 0)) * gap)) / 2
        var lefts: [Double] = []
        let middle = bounds.height / 2
        for (i, outline) in dots.enumerated() {
            lefts.append(Double(left))
            let w = widths[i]
            let h = CGFloat(Core.TrainingProgress.between(dot, Int(Self.currentHeight), shares[i]))
            let frame = CGRect(x: left, y: middle - h / 2, width: w, height: h)
            outline.ring.frame = frame
            outline.ring.cornerRadius = h / 2
            let line = CGFloat(Metrics.outline)
            outline.inside.frame = CGRect(x: line, y: line, width: w - 2 * line, height: h - 2 * line)
            outline.inside.cornerRadius = h / 2 - line
            if i == looking || i < done {
                paint(outline, filled: true)
            } else if i == done {
                paint(outline, filled: false)
            } else {
                outline.ring.isHidden = false
                outline.ring.colors = [theme.color(theme.palette.emptyMark).cgColor, theme.color(theme.palette.emptyMark).cgColor]
                outline.inside.isHidden = true
            }
            left += w + gap
        }
        dotLefts = lefts
        dotWidths = widths.map(Double.init)
    }

    /// Paints a dot with the accent gradient, filled or as a ring.
    private func paint(_ outline: (ring: CAGradientLayer, inside: CALayer), filled: Bool) {
        outline.ring.colors = [theme.color(theme.palette.gradientTop).cgColor, theme.color(theme.palette.gradientBottom).cgColor]
        outline.inside.isHidden = filled
    }

    @objc private func tapped(_ tap: UITapGestureRecognizer) {
        guard total > 0, total <= Core.TrainingProgress.mostDots else { return }
        let x = Double(tap.location(in: self).x)
        if let dot = Core.TrainingProgress.dotAt(x, dotLefts, dotWidths, reach: Double(Self.reach)) { onDot(dot) }
    }

    /// VoiceOver's activation comes back to the test being asked while one is looked back at.
    override func accessibilityActivate() -> Bool {
        guard looking != nil else { return false }
        onDot(done)
        return true
    }

    /// A dot's side, in points.
    private static let dot: Float = 8

    /// The current test's pill, and the one looked back at, in points.
    private static let currentWidth: Float = 22
    private static let currentHeight: Float = 10

    /// The corner of every dot, round enough for the tallest one to be a pill.
    private static let pill: Float = currentHeight / 2

    /// Between two dots, in points.
    private static let gap: Float = 6

    /// The bar's thickness, in points.
    private static let bar: Float = 4

    /// How far from a dot's middle a tap still lands on it, in points.
    private static let reach: Float = 16
}
