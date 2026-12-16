import Core
import UIKit

/// A thin track filled from the left to `fraction` of its width, in the top level's gradient.
@MainActor
final class GoalBar: UIView {
    private let theme: Theme

    /// How far the bar is filled, 0 to 1.
    var fraction: Float {
        didSet {
            fraction = min(max(fraction, 0), 1)
            setNeedsDisplay()
        }
    }

    init(theme: Theme, fraction: Float) {
        self.theme = theme
        self.fraction = min(max(fraction, 0), 1)
        super.init(frame: .zero)
        isOpaque = false
        backgroundColor = .clear
        contentMode = .redraw
    }

    required init?(coder: NSCoder) { nil }

    override func draw(_ rect: CGRect) {
        guard let context = UIGraphicsGetCurrentContext() else { return }
        let p = theme.palette
        let radius = bounds.height / 2
        context.setFillColor(theme.color(p.background).cgColor)
        context.addPath(UIBezierPath(roundedRect: bounds, cornerRadius: radius).cgPath)
        context.fillPath()
        if fraction <= 0 { return }
        let filled = CGRect(x: 0, y: 0, width: max(bounds.height, bounds.width * CGFloat(fraction)), height: bounds.height)
        let colors = [theme.color(p.gradientTop).cgColor, theme.color(p.gradientBottom).cgColor] as CFArray
        guard let gradient = CGGradient(colorsSpace: CGColorSpaceCreateDeviceRGB(), colors: colors, locations: [0, 1]) else { return }
        context.saveGState()
        context.addPath(UIBezierPath(roundedRect: filled, cornerRadius: radius).cgPath)
        context.clip()
        context.drawLinearGradient(gradient, start: .zero, end: CGPoint(x: bounds.width, y: 0), options: [])
        context.restoreGState()
    }
}
