import Core
import UIKit

/// One round cell of a `PickerGrid`: a book, chapter or verse named by `label`, read out as
/// `description`. An end of the pick is filled with the gradient and its label bold, a verse
/// inside the pick ringed. The label shrinks with the cell, so a small cell still holds it.
@MainActor
final class PickerCell: PressControl {
    private let theme: Theme
    private let text = UILabel()
    private let end: CAGradientLayer
    private let ring: (ring: CAGradientLayer, inside: CALayer)

    var label: String {
        didSet { if label != oldValue { setNeedsLayout() } }
    }

    var mark: AddressPick.Mark = .unmarked {
        didSet {
            guard mark != oldValue else { return }
            paint()
            setNeedsLayout()
        }
    }

    init(theme: Theme, clock: FrameClock, label: String, description: String, onTap: @escaping () -> Void) {
        self.theme = theme
        self.label = label
        end = theme.gradient(radius: Metrics.cornerPill)
        ring = theme.gradientOutline(radius: Metrics.cornerPill)
        super.init(clock: clock, description: description, onPress: onTap)
        layer.addSublayer(end)
        layer.addSublayer(ring.ring)
        text.textAlignment = .center
        text.isAccessibilityElement = false
        addSubview(text)
        paint()
    }

    required init?(coder: NSCoder) { nil }

    override func layoutSubviews() {
        super.layoutSubviews()
        let inset = bounds.width * Self.inset
        let filled = bounds.insetBy(dx: inset, dy: inset)
        let radius = filled.width / 2
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        end.frame = filled
        end.cornerRadius = radius
        ring.ring.frame = filled
        ring.ring.cornerRadius = radius
        let outline = CGFloat(Metrics.outline)
        ring.inside.frame = filled.offsetBy(dx: -filled.minX, dy: -filled.minY).insetBy(dx: outline, dy: outline)
        ring.inside.cornerRadius = max(radius - outline, 0)
        CATransaction.commit()
        fitLabel()
    }

    override func traitCollectionDidChange(_ previous: UITraitCollection?) {
        super.traitCollectionDidChange(previous)
        if traitCollection.preferredContentSizeCategory != previous?.preferredContentSizeCategory { setNeedsLayout() }
    }

    /// Sets the label at the body text's size, or smaller to fit the cell: at most `textShare` of
    /// its height and `labelWidth` of its width.
    private func fitLabel() {
        let weight: UIFont.Weight = mark == .end ? .bold : .regular
        var size = min(theme.font(.body).pointSize, bounds.height * Self.textShare)
        let room = bounds.width * Self.labelWidth
        let wide = (label as NSString).size(withAttributes: [.font: UIFont.systemFont(ofSize: size, weight: weight)]).width
        if wide > room, wide > 0 { size *= room / wide }
        text.attributedText = NSAttributedString(
            string: label,
            attributes: [
                .font: UIFont.systemFont(ofSize: max(size, 1), weight: weight),
                .foregroundColor: theme.color(mark == .end ? theme.palette.onAccent : theme.palette.text),
            ])
        text.frame = bounds
    }

    private func paint() {
        end.isHidden = mark != .end
        ring.ring.isHidden = mark != .inside
        accessibilityTraits = mark == .unmarked ? .button : [.button, .selected]
    }

    /// The ring and fill stay this share of the cell inside its edge, so neighbours never touch.
    private static let inset: CGFloat = 0.04

    /// The label's height as a share of the cell's, at most the body text's size.
    private static let textShare: CGFloat = 0.36

    /// The widest a label may be, as a share of the cell's width.
    private static let labelWidth: CGFloat = 0.84
}
