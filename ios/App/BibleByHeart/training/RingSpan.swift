import Core
import UIKit

/// A word drawn in an amber ring, with room for the ring at its sides: the right word shown where
/// a wrong one was given.
@MainActor
enum RingSpan {
    /// `word` in its ring, set with `attributes` (a font among them), as one piece of text.
    static func of(_ word: String, attributes: [NSAttributedString.Key: Any], theme: Theme) -> NSAttributedString {
        let font = attributes[.font] as? UIFont ?? theme.font(.scripture)
        var drawn = attributes
        drawn[.paragraphStyle] = nil
        let text = NSAttributedString(string: word, attributes: drawn)
        let side = CGFloat(ringSide)
        let size = CGSize(width: ceil(text.size().width + 2 * side), height: ceil(font.ascender - font.descender))
        let stroke = CGFloat(Metrics.outline)
        let ring = theme.color(theme.palette.accent)
        let image = UIGraphicsImageRenderer(size: size).image { _ in
            // The ring stays inside the letters' own height, so the last line of the text never clips it.
            let bounds = CGRect(origin: .zero, size: size).insetBy(dx: stroke / 2, dy: stroke / 2)
            let path = UIBezierPath(roundedRect: bounds, cornerRadius: bounds.height / 2)
            path.lineWidth = stroke
            ring.setStroke()
            path.stroke()
            text.draw(at: CGPoint(x: side, y: (size.height - text.size().height) / 2))
        }
        return TextPiece.of(image, size: size, font: font, attributes: attributes)
    }

    /// Room between a ringed word and its ring at either side, in points.
    private static let ringSide: Float = 5
}

/// A drawn piece standing in a line of text, as tall as its letters, on their baseline.
@MainActor
enum TextPiece {
    /// `image` of `size` as one character of text set with `attributes`, its bottom at `font`'s descent.
    static func of(_ image: UIImage, size: CGSize, font: UIFont, attributes: [NSAttributedString.Key: Any]) -> NSAttributedString {
        let attachment = NSTextAttachment()
        attachment.image = image
        attachment.bounds = CGRect(x: 0, y: font.descender, width: size.width, height: size.height)
        let piece = NSMutableAttributedString(attachment: attachment)
        var kept = attributes
        kept[.foregroundColor] = nil
        piece.addAttributes(kept, range: NSRange(location: 0, length: piece.length))
        return piece
    }
}
