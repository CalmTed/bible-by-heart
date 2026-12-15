import Core
import UIKit

/// A raised surface with rounded corners that stacks its arranged children from top to bottom.
@MainActor
final class Card: UIStackView {
    init(theme: Theme) {
        super.init(frame: .zero)
        axis = .vertical
        let edge = CGFloat(Metrics.screenEdge)
        isLayoutMarginsRelativeArrangement = true
        directionalLayoutMargins = NSDirectionalEdgeInsets(top: edge, leading: edge, bottom: edge, trailing: edge)
        theme.rounded(layer, color: theme.palette.surface, radius: Metrics.corner)
    }

    required init(coder: NSCoder) { fatalError("built in code only") }
}
