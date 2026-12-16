import Core
import UIKit

/// The see-through backdrop behind a button fixed at the bottom of a screen whose content
/// scrolls under it: the screen's background, clear at its top and fading in gradually over
/// `fade` above the button, then `shade` see-through down to the screen's edge, so the content
/// passing under the button reads as going under it. It takes no touches. Its maker pins it to
/// the screen's bottom and sides and keeps it `height(buttonBottom:)` tall.
@MainActor
final class BottomBackdrop: UIView {
    /// How far above the button the backdrop fades in, in points.
    static let fade: Float = Metrics.spaceXXXL

    /// How much of the content the backdrop hides under and around the button.
    static let shade: Float = 0.85

    private let gradient = CAGradientLayer()

    init(theme: Theme) {
        super.init(frame: .zero)
        isUserInteractionEnabled = false
        isAccessibilityElement = false
        let background = theme.color(theme.palette.background)
        let shaded = background.withAlphaComponent(CGFloat(Self.shade)).cgColor
        gradient.colors = [background.withAlphaComponent(0).cgColor, shaded, shaded]
        layer.addSublayer(gradient)
    }

    required init?(coder: NSCoder) { nil }

    /// The height that covers a button of the standard height whose bottom is `buttonBottom`
    /// points above the screen's bottom edge.
    static func height(buttonBottom: CGFloat) -> CGFloat {
        buttonBottom + CGFloat(Metrics.buttonHeight) + CGFloat(fade)
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        gradient.frame = bounds
        let fadeEnd = bounds.height > 0 ? min(max(CGFloat(Self.fade) / bounds.height, 0), 1) : 0
        gradient.locations = [0, NSNumber(value: Double(fadeEnd)), 1]
        CATransaction.commit()
    }
}
