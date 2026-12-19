import Core
import UIKit

/// Where the passages stand: a row per level, the top level first, each with a bar as long as its
/// share of the verses of the fullest level and "8 · 34 verses" at the end. The top level's bar is
/// in the full gradient, the lower ones paler the lower they are. A level with no passage has only
/// its empty track. A tap on a row runs `onLevelTap` with its level.
///
/// The bars are drawn empty until `grow` or `settle`.
@MainActor
final class LevelBars: UIView {
    private struct Row {
        let level: PassageLevel
        let label: String
        let count: String
        let verses: Int
    }

    private let theme: Theme
    private let strings: Strings
    private let clock: FrameClock
    private var rows: [Row] = []

    /// How far the bars have grown, 0 to 1; each bar starts a little after the one above it.
    private var shown: Float = 1
    private lazy var growth = AnimatedValue(clock: clock, initial: 1, threshold: 0.002) { [weak self] in
        self?.shown = $0
        self?.setNeedsDisplay()
    }

    var onLevelTap: (PassageLevel) -> Void = { _ in }

    private let labelFont: UIFont
    private let topLabelFont: UIFont
    private let countFont: UIFont
    private let topCountFont: UIFont

    init(theme: Theme, clock: FrameClock, strings: Strings) {
        self.theme = theme
        self.clock = clock
        self.strings = strings
        labelFont = theme.font(TextStyle(font: .sansMedium, size: Self.textSize))
        topLabelFont = theme.font(TextStyle(font: .sansBold, size: Self.textSize))
        countFont = theme.font(TextStyle(font: .sans, size: Self.textSize))
        topCountFont = labelFont
        super.init(frame: .zero)
        isOpaque = false
        backgroundColor = .clear
        contentMode = .redraw
        isAccessibilityElement = true
        accessibilityTraits = .button
        addGestureRecognizer(UITapGestureRecognizer(target: self, action: #selector(tapped(_:))))
    }

    required init?(coder: NSCoder) { nil }

    override var intrinsicContentSize: CGSize {
        CGSize(width: UIView.noIntrinsicMetric, height: CGFloat(Self.row) * CGFloat(PassageLevel.allCases.count))
    }

    /// Shows `byLevel`.
    func show(_ byLevel: [PassageLevel: PassageCount]) {
        rows = PassageLevel.allCases.reversed().map { level in
            let count = byLevel[level] ?? PassageCount(0, 0)
            return Row(
                level: level, label: strings.format("stats_level", level.number),
                count: strings.format("stats_level_count", count.passages, strings.plural("home_week_verses", count.verses)),
                verses: count.verses
            )
        }
        accessibilityLabel = rows.map { "\($0.label): \($0.count)" }.joined(separator: ", ")
        setNeedsDisplay()
    }

    /// Lets the bars grow out from the left one after another.
    func grow() { growth.animateTo(1, spring: Motion.gentle) }

    /// Shows the bars with no length until `grow` or `settle`.
    func clear() { growth.snapTo(0) }

    /// Shows the bars at full length at once.
    func settle() { growth.snapTo(1) }

    override func didMoveToWindow() {
        super.didMoveToWindow()
        if window == nil && growth.isAnimating { settle() }
    }

    @objc private func tapped(_ gesture: UITapGestureRecognizer) {
        let i = Int(gesture.location(in: self).y / CGFloat(Self.row))
        if rows.indices.contains(i) { onLevelTap(rows[i].level) }
    }

    override func draw(_ rect: CGRect) {
        guard let context = UIGraphicsGetCurrentContext(), !rows.isEmpty else { return }
        let p = theme.palette
        let row = CGFloat(Self.row)
        let gap = CGFloat(Self.gap)
        let labelWidth = (rows.map { width($0.label, topLabelFont) }.max() ?? 0) + gap
        let countWidth = (rows.map { width($0.count, topCountFont) }.max() ?? 0) + gap
        let barMax = bounds.width - labelWidth - countWidth
        if barMax <= 0 { return }
        let most = rows.map(\.verses).max() ?? 0
        let half = CGFloat(Self.barHalf)
        for (i, entry) in rows.enumerated() {
            let top = entry.level == .five
            let cy = row * CGFloat(i) + row / 2
            text(entry.label, top ? topLabelFont : labelFont, top ? p.text : p.textSecond, x: 0, cy: cy)
            let count = top ? topCountFont : countFont
            text(entry.count, count, top ? p.text : p.textSecond, x: bounds.width - width(entry.count, count), cy: cy)
            let track = CGRect(x: labelWidth, y: cy - half, width: barMax, height: half * 2)
            context.setFillColor(theme.color(p.background).cgColor)
            context.addPath(UIBezierPath(roundedRect: track, cornerRadius: half).cgPath)
            context.fillPath()
            if entry.verses == 0 || most == 0 { continue }
            let full = max(half * 2, barMax * CGFloat(entry.verses) / CGFloat(most))
            let length = full * CGFloat(Core.Entrance.grown(shown, index: i, count: rows.count))
            if length <= 0 { continue }
            let bar = UIBezierPath(
                roundedRect: CGRect(x: labelWidth, y: track.minY, width: length, height: track.height), cornerRadius: half)
            if top {
                // The gradient spans the whole bar, so the bar shows more of it as it grows.
                let colors = [theme.color(p.gradientTop).cgColor, theme.color(p.gradientBottom).cgColor] as CFArray
                guard let gradient = CGGradient(colorsSpace: CGColorSpaceCreateDeviceRGB(), colors: colors, locations: [0, 1]) else {
                    continue
                }
                context.saveGState()
                context.addPath(bar.cgPath)
                context.clip()
                context.drawLinearGradient(
                    gradient, start: CGPoint(x: labelWidth, y: 0), end: CGPoint(x: labelWidth + full, y: 0), options: [])
                context.restoreGState()
            } else {
                let shade = Self.palest + Self.palerStep * Float(entry.level.number)
                context.setFillColor(theme.color(blend(p.emptyMark, p.gradientTop, shade)).cgColor)
                context.addPath(bar.cgPath)
                context.fillPath()
            }
        }
    }

    private func width(_ text: String, _ font: UIFont) -> CGFloat { (text as NSString).size(withAttributes: [.font: font]).width }

    private func text(_ text: String, _ font: UIFont, _ color: UInt32, x: CGFloat, cy: CGFloat) {
        (text as NSString).draw(
            at: CGPoint(x: x, y: cy - font.lineHeight / 2), withAttributes: [.font: font, .foregroundColor: theme.color(color)]
        )
    }

    /// A level's row height, in points.
    private static let row: Float = 40
    private static let barHalf: Float = 9
    private static let gap: Float = 10
    private static let textSize: Float = 13

    /// How far a level's bar is from the empty-mark gray to the gradient's top: level 1 is the palest.
    private static let palest: Float = 0.25
    private static let palerStep: Float = 0.15
}
