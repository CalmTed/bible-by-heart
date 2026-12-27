import Core
import UIKit

/// Draws `artwork` as large as fits, centered, never stretched. Its paths are built once; the
/// view is `height` points high unless its maker sizes it, its width follows the artwork's own
/// proportion. A picture says nothing to VoiceOver; its maker names what it stands for.
@MainActor
final class ArtworkView: UIView {
    private let artwork: Artwork
    private let painter: ArtworkPainter
    private let height: CGFloat

    init(_ artwork: Artwork, theme: Theme, height: Float) {
        self.artwork = artwork
        painter = ArtworkPainter(artwork, theme: theme)
        self.height = CGFloat(height)
        super.init(frame: .zero)
        isOpaque = false
        backgroundColor = .clear
        contentMode = .redraw
        isAccessibilityElement = false
    }

    required init?(coder: NSCoder) { nil }

    override var intrinsicContentSize: CGSize {
        CGSize(width: height * CGFloat(artwork.width / artwork.height), height: height)
    }

    override func draw(_ rect: CGRect) {
        guard let context = UIGraphicsGetCurrentContext() else { return }
        let scale = min(bounds.width / CGFloat(artwork.width), bounds.height / CGFloat(artwork.height))
        context.saveGState()
        context.translateBy(
            x: (bounds.width - CGFloat(artwork.width) * scale) / 2,
            y: (bounds.height - CGFloat(artwork.height) * scale) / 2
        )
        context.scaleBy(x: scale, y: scale)
        painter.draw(in: context)
        context.restoreGState()
    }
}
