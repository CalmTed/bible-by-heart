import Core
import UIKit

/// The train modes to choose from, in a sheet that grows up out of the Train button `from`: its
/// outline widens and rises from the button's to its own on the move spring while the button's
/// gradient fades into the card color and the rows come into sight; closing runs it back.
///
/// One row per mode with how many passages a session of it takes; the `active` one is marked,
/// and a mode that takes none cannot be chosen. A tap on a row closes the sheet and runs
/// `onChoose` with the mode's id; a tap beside the sheet only closes it.
@MainActor
final class TrainModeSheet: UIView {
    private let theme: Theme
    private let from: UIView
    private let onChoose: (String) -> Void
    private let dim = UIControl()
    private let sheet = UIView()
    private let scroll = UIScrollView()
    private let rows = UIStackView()
    private let outline = CAShapeLayer()
    private let cover: CAGradientLayer

    /// The sheet is running back into the button and about to take itself away; it takes no more choices.
    private(set) var isClosing = false

    /// How far the sheet has grown, from the Train button (0) to its own size (1).
    private var grown: AnimatedValue?
    private var grownValue: Float = 0

    init(
        theme: Theme,
        clock: FrameClock,
        strings: Strings,
        modes: [HomeTrainMode],
        active: String?,
        from: UIView,
        onChoose: @escaping (String) -> Void
    ) {
        self.theme = theme
        self.from = from
        self.onChoose = onChoose
        cover = theme.gradient()
        super.init(frame: .zero)
        accessibilityViewIsModal = true
        let p = theme.palette

        dim.backgroundColor = theme.color(p.backdrop)
        dim.isAccessibilityElement = false
        dim.addTarget(self, action: #selector(closeTapped), for: .touchUpInside)
        addSubview(dim)

        theme.rounded(sheet.layer, color: p.surface, radius: 0)
        sheet.layer.mask = outline
        addSubview(sheet)

        rows.axis = .vertical
        rows.isLayoutMarginsRelativeArrangement = true
        rows.directionalLayoutMargins = NSDirectionalEdgeInsets(top: 0, leading: 0, bottom: CGFloat(Metrics.spaceS), trailing: 0)
        let edge = CGFloat(Metrics.screenEdge)
        let heading = Label(theme: theme, style: .heading, text: strings("home_train_modes"))
        heading.accessibilityTraits = .header
        let headingRow = UIStackView(arrangedSubviews: [heading])
        headingRow.isLayoutMarginsRelativeArrangement = true
        headingRow.directionalLayoutMargins = NSDirectionalEdgeInsets(
            top: edge, leading: edge, bottom: CGFloat(Metrics.spaceS), trailing: edge)
        rows.addArrangedSubview(headingRow)
        for mode in modes {
            let row = ListRow(theme: theme, clock: clock, title: mode.name) { [weak self] in self?.choose(mode.id) }
            row.subtitle = strings.plural("home_train_mode_passages", mode.passages)
            if mode.id == active {
                row.setTrailing(Label(theme: theme, style: .bodyStrong, text: Self.check, color: p.accent))
                row.accessibilityTraits.insert(.selected)
            }
            row.isEnabled = mode.passages > 0
            rows.addArrangedSubview(row)
        }
        scroll.showsVerticalScrollIndicator = false
        scroll.addSubview(rows)
        sheet.addSubview(scroll)
        sheet.layer.addSublayer(cover)

        let grown = AnimatedValue(clock: clock, initial: 0, threshold: 0.002) { [weak self] value in
            self?.grownValue = value
            self?.applyGrowth()
        }
        self.grown = grown
        applyGrowth()
    }

    required init?(coder: NSCoder) { nil }

    /// Shows the sheet over `host`, which fills the screen, standing `bottom` points above its
    /// foot and `side` in from its sides.
    func show(in host: UIView, side: CGFloat, bottom: CGFloat) {
        frame = host.bounds
        autoresizingMask = [.flexibleWidth, .flexibleHeight]
        host.addSubview(self)
        dim.frame = bounds
        let width = bounds.width - 2 * side
        let content = rows.systemLayoutSizeFitting(
            CGSize(width: width, height: UIView.layoutFittingCompressedSize.height),
            withHorizontalFittingPriority: .required, verticalFittingPriority: .fittingSizeLevel
        ).height
        // At most most of the screen, so a long list scrolls inside it and the dimmed room above still closes it.
        let height = min(content, bounds.height - bottom - bounds.height / CGFloat(Self.topShare))
        sheet.frame = CGRect(x: side, y: bounds.height - bottom - height, width: width, height: height)
        scroll.frame = sheet.bounds
        rows.frame = CGRect(x: 0, y: 0, width: width, height: content)
        scroll.contentSize = rows.frame.size
        UIAccessibility.post(notification: .screenChanged, argument: rows.arrangedSubviews.first)
        grown?.animateTo(1, spring: Motion.move)
    }

    @objc private func closeTapped() { close() }

    override func accessibilityPerformEscape() -> Bool {
        close()
        return true
    }

    /// Runs the sheet back into the Train button and takes it away; a sheet already closing ignores taps.
    func close() {
        if isClosing { return }
        isClosing = true
        isUserInteractionEnabled = false
        grown?.animateTo(0, spring: Motion.move) { [weak self] in
            self?.removeFromSuperview()
            self?.grown = nil
            UIAccessibility.post(notification: .screenChanged, argument: nil)
        }
    }

    private func choose(_ id: String) {
        if isClosing { return }
        close()
        onChoose(id)
    }

    private func applyGrowth() {
        // The spring may pass its target a little; the shares stay within their range.
        let t = CGFloat(min(max(grownValue, 0), 1))
        alpha = t
        // The rows come in over the second half of the growth, once there is room for them.
        rows.alpha = min(max((t - 0.5) * 2, 0), 1)
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        let own = sheet.bounds
        let corner = CGFloat(Metrics.corner)
        let button = from.window != nil && own.width > 0 ? from.convert(from.bounds, to: sheet) : own
        let g = CGFloat(grownValue)
        func mix(_ a: CGFloat, _ b: CGFloat) -> CGFloat { a + (b - a) * g }
        let shape = CGRect(
            x: mix(button.minX, own.minX), y: mix(button.minY, own.minY),
            width: mix(button.width, own.width), height: mix(button.height, own.height)
        )
        let radius = corner + (button.height / 2 - corner) * (1 - t)
        outline.frame = own
        outline.path = UIBezierPath(roundedRect: shape, cornerRadius: radius).cgPath
        cover.frame = shape
        cover.cornerRadius = radius
        cover.opacity = Float(min(max(1 - t * 2, 0), 1))
        CATransaction.commit()
    }

    private static let check = "✓"

    /// The room left above the sheet: a fifth of the screen at least.
    private static let topShare: Float = 5
}
