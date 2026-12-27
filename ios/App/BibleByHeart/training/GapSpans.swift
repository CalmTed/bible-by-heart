import Core
import UIKit

/// Level 3's text as its card draws it, from the pieces `Core.GapText` gives: a word put back
/// reads as the rest; a gap is a line as wide as its word, the next one a thick amber line, a
/// held one empty room; the ringed word in its ring. The missing word itself is never in the
/// text, so it cannot be read out or copied before it is put back.
@MainActor
enum GapSpans {
    /// The text to show, where each word of it starts, and what VoiceOver reads.
    struct Drawn {
        let text: NSAttributedString
        let starts: [Int]
        let spoken: String
    }

    /// `shown` set with `attributes`, a font among them.
    static func of(_ shown: Core.GapText.Shown, attributes: [NSAttributedString.Key: Any], theme: Theme) -> Drawn {
        let font = attributes[.font] as? UIFont ?? theme.font(.scripture)
        let text = NSMutableAttributedString()
        var starts: [Int] = []
        var spoken: [String] = []
        for (i, piece) in shown.pieces.enumerated() {
            if i > 0 { text.append(NSAttributedString(string: " ", attributes: attributes)) }
            starts.append(text.length)
            switch piece.look {
            case .word:
                text.append(NSAttributedString(string: piece.word, attributes: attributes))
                spoken.append(piece.word)
            case .ringed:
                text.append(RingSpan.of(piece.word, attributes: attributes, theme: theme))
                spoken.append(piece.word)
            case .empty, .next, .held:
                text.append(gap(piece.word, piece.look, font: font, attributes: attributes, theme: theme))
                spoken.append("…")
            }
        }
        return Drawn(text: text, starts: starts, spoken: spoken.joined(separator: " "))
    }

    /// A gap as wide as `word`, which it never draws.
    private static func gap(
        _ word: String, _ look: Core.GapText.Look, font: UIFont, attributes: [NSAttributedString.Key: Any], theme: Theme
    ) -> NSAttributedString {
        var measured = attributes
        measured[.paragraphStyle] = nil
        let width = max(ceil(NSAttributedString(string: word, attributes: measured).size().width), CGFloat(minWidth))
        let size = CGSize(width: width, height: ceil(font.ascender - font.descender))
        let next = look == .next
        let thickness = CGFloat(next ? nextLine : line)
        let color = theme.color(next ? theme.palette.accent : theme.palette.textSecond)
        let image = UIGraphicsImageRenderer(size: size).image { _ in
            guard look != .held else { return }
            let y = font.ascender - font.descender * CGFloat(baselineShare)
            let path = UIBezierPath()
            path.move(to: CGPoint(x: thickness / 2, y: y))
            path.addLine(to: CGPoint(x: width - thickness / 2, y: y))
            path.lineWidth = thickness
            path.lineCapStyle = .round
            color.setStroke()
            path.stroke()
        }
        return TextPiece.of(image, size: size, font: font, attributes: attributes)
    }

    /// The thinnest a gap gets, in points, so a short word's gap is still there to see.
    private static let minWidth: Float = 14

    /// A gap's line, and the next gap's thicker one, in points.
    private static let line: Float = 1.5
    private static let nextLine: Float = 3

    /// How far between the baseline and the lowest letters a gap's line stands.
    private static let baselineShare: Float = 0.6
}
