import Core
import UIKit

/// Home's menu in reach of the thumb: a floating pill in the card color with Passages at the
/// left, a wide gradient Train in the middle and Stats at the right; each sinks under the finger.
/// `passages`, `train` and `stats` run on a tap. The first time it is shown it rises in from
/// below the screen's edge.
@MainActor
final class HomeToolbar: UIView {
    private let strings: Strings
    private let trainLabel: Label
    private let passagesButton: Pressable
    private let statsButton: Pressable

    /// The wide gradient Train button in the middle.
    let trainButton: Pressable
    private let trainFill: CAGradientLayer

    /// How far down it still is, as a share of the way from below the edge to its place.
    private var rise: AnimatedValue?
    private var risen = false

    init(
        theme: Theme, clock: FrameClock, strings: Strings, passages: @escaping () -> Void, train: @escaping () -> Void,
        stats: @escaping () -> Void
    ) {
        self.strings = strings
        let p = theme.palette
        trainLabel = Label(theme: theme, style: .button, text: strings("home_train"))
        passagesButton = HomeToolbar.side(theme, clock, PassagesIcon.of(p.text), strings("home_passages"), passages)
        statsButton = HomeToolbar.side(theme, clock, StatsIcon.of(p.text), strings("home_stats"), stats)
        trainButton = Pressable(clock: clock, description: strings("home_train"), onPress: train)
        trainFill = theme.gradient()
        super.init(frame: .zero)
        theme.rounded(layer, color: p.surface, radius: 0)

        trainButton.layer.insertSublayer(trainFill, at: 0)
        let play = ArtworkView(PlayIcon.of(p.text), theme: theme, height: Self.play)
        let content = UIStackView(arrangedSubviews: [play, trainLabel])
        content.axis = .horizontal
        content.alignment = .center
        content.spacing = CGFloat(Metrics.spaceS)
        NSLayoutConstraint.activate([
            play.widthAnchor.constraint(equalToConstant: CGFloat(Self.play)),
            play.heightAnchor.constraint(equalToConstant: CGFloat(Self.play)),
        ])
        trainButton.center(content)

        for part in [passagesButton, trainButton, statsButton] { addSubview(part) }
    }

    required init?(coder: NSCoder) { nil }

    /// Names the middle button: Train, or the way to add passages when there are none to train.
    func showTrain(hasPassages: Bool) {
        let title = strings(hasPassages ? "home_train" : "home_add_passages")
        trainLabel.show(title)
        trainButton.accessibilityLabel = title
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        let inset = CGFloat(Self.inset)
        let inner = bounds.insetBy(dx: inset, dy: inset)
        let side = (inner.width * CGFloat(Self.sideShare)).rounded()
        let middle = inner.width - 2 * side
        // Set through bounds and center, so a part sinking under the finger keeps its place.
        place(passagesButton, CGRect(x: inner.minX, y: inner.minY, width: side, height: inner.height))
        place(trainButton, CGRect(x: inner.minX + side, y: inner.minY, width: middle, height: inner.height))
        place(statsButton, CGRect(x: inner.maxX - side, y: inner.minY, width: side, height: inner.height))
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        layer.cornerRadius = bounds.height / 2
        trainFill.frame = trainButton.bounds
        trainFill.cornerRadius = trainButton.bounds.height / 2
        CATransaction.commit()
        applyRise()
    }

    private func place(_ view: UIView, _ frame: CGRect) {
        view.bounds = CGRect(origin: .zero, size: frame.size)
        view.center = CGPoint(x: frame.midX, y: frame.midY)
    }

    override func didMoveToWindow() {
        super.didMoveToWindow()
        guard window != nil, !risen else { return }
        risen = true
        let rise = AnimatedValue(clock: trainButton.clock, initial: 1, threshold: 0.001) { [weak self] _ in self?.applyRise() }
        self.rise = rise
        applyRise()
        rise.animateTo(0, spring: Motion.move) { [weak self] in self?.rise = nil }
    }

    /// Down by its own height and the room under it, so it starts wholly below the screen's edge.
    private func applyRise() {
        guard let rise, let host = superview else {
            transform = .identity
            return
        }
        let below = host.bounds.height - (center.y + bounds.height / 2)
        transform = CGAffineTransform(translationX: 0, y: CGFloat(rise.value) * (bounds.height + below))
    }

    /// A side item: its icon over its name.
    private static func side(_ theme: Theme, _ clock: FrameClock, _ icon: Artwork, _ label: String, _ onPress: @escaping () -> Void)
        -> Pressable
    {
        let button = Pressable(clock: clock, description: label, onPress: onPress)
        let side = CGFloat(IconButton.icon)
        let picture = ArtworkView(icon, theme: theme, height: IconButton.icon)
        let name = Label(theme: theme, style: .captionStrong, text: label, color: theme.palette.textSecond)
        name.textAlignment = .center
        name.numberOfLines = 1
        let column = UIStackView(arrangedSubviews: [picture, name])
        column.axis = .vertical
        column.alignment = .center
        column.spacing = CGFloat(Metrics.spaceXS)
        NSLayoutConstraint.activate([
            picture.widthAnchor.constraint(equalToConstant: side),
            picture.heightAnchor.constraint(equalToConstant: side),
        ])
        button.center(column)
        return button
    }

    /// The toolbar's height, in points.
    static let height: Float = 72

    /// Between the pill's edge and the Train button, in points.
    private static let inset: Float = 8

    /// The play triangle's side, in points.
    private static let play: Float = 20

    /// The share of the width each side item takes; Train takes the rest (0.44).
    private static let sideShare: Float = 0.28
}

extension HomeToolbar {
    /// A part of the toolbar that acts as a button and sinks under the finger.
    @MainActor
    final class Pressable: PressControl {
        let clock: FrameClock

        init(clock: FrameClock, description: String, onPress: @escaping () -> Void) {
            self.clock = clock
            super.init(clock: clock, description: description, onPress: onPress)
        }

        required init?(coder: NSCoder) { nil }

        /// Puts `content` in the middle, letting the touches through to the button.
        func center(_ content: UIView) {
            content.isUserInteractionEnabled = false
            content.translatesAutoresizingMaskIntoConstraints = false
            addSubview(content)
            NSLayoutConstraint.activate([
                content.centerXAnchor.constraint(equalTo: centerXAnchor),
                content.centerYAnchor.constraint(equalTo: centerYAnchor),
                content.leadingAnchor.constraint(greaterThanOrEqualTo: leadingAnchor),
                content.trailingAnchor.constraint(lessThanOrEqualTo: trailingAnchor),
            ])
        }
    }
}
