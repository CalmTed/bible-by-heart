import Core
import UIKit

/// The names of `pages` side by side in a pill, a gradient plate under the current one. The
/// plate follows the pages' position, so it slides with the finger during a swipe; a tap on a
/// name moves the pages there.
@MainActor
final class PageSwitch: UIView {
    private let theme: Theme
    private let pages: Pages
    private let plate: CAGradientLayer
    private var labels: [UILabel] = []
    private let names: [String]

    init(theme: Theme, names: [String], pages: Pages) {
        self.theme = theme
        self.pages = pages
        self.names = names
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
        follow(Float(pages.current))
    }

    required init?(coder: NSCoder) { nil }

    override var intrinsicContentSize: CGSize {
        CGSize(width: UIView.noIntrinsicMetric, height: CGFloat(Self.height))
    }

    /// Puts the plate at `position`, in pages, and lights the names it lies under.
    func follow(_ position: Float) {
        guard !labels.isEmpty else { return }
        let share = bounds.width / CGFloat(labels.count)
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        plate.frame = CGRect(x: CGFloat(position) * share, y: 0, width: share, height: bounds.height)
        Pill.round(layer, plate)
        CATransaction.commit()
        let p = theme.palette
        for (i, label) in labels.enumerated() {
            let near = min(max(1 - abs(position - Float(i)), 0), 1)
            theme.style(label, names[i], .bodyStrong, color: blend(p.textSecond, p.onAccent, near))
            label.accessibilityTraits = pages.current == i ? [.button, .selected] : .button
        }
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        let share = bounds.width / CGFloat(max(labels.count, 1))
        for (i, label) in labels.enumerated() {
            label.frame = CGRect(x: CGFloat(i) * share, y: 0, width: share, height: bounds.height)
        }
        follow(pages.position)
    }

    @objc private func tapped(_ recognizer: UITapGestureRecognizer) {
        guard let index = recognizer.view?.tag else { return }
        pages.go(index)
    }

    private static let height: Float = 44
}
