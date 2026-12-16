import Core
import UIKit

/// The five levels of a passage as dots: the first `level` of them filled, the rest empty.
@MainActor
final class LevelDots: UIView {
    private let theme: Theme
    private let level: Int

    init(theme: Theme, level: Int) {
        self.theme = theme
        self.level = level
        super.init(frame: .zero)
        isOpaque = false
        backgroundColor = .clear
        contentMode = .redraw
        isAccessibilityElement = false
    }

    required init?(coder: NSCoder) { nil }

    override func draw(_ rect: CGRect) {
        guard let context = UIGraphicsGetCurrentContext() else { return }
        let p = theme.palette
        let radius = bounds.width / 10
        for i in 0..<Self.dots {
            let cx = bounds.width / 2 + CGFloat(i - Self.dots / 2) * radius * Self.spacing
            let r = radius * Self.dot
            context.setFillColor(theme.color(i < level ? p.gradientBottom : p.emptyMark).cgColor)
            context.fillEllipse(in: CGRect(x: cx - r, y: bounds.height / 2 - r, width: 2 * r, height: 2 * r))
        }
    }

    private static let dots = 5
    private static let spacing: CGFloat = 2.1
    private static let dot: CGFloat = 0.85
}
