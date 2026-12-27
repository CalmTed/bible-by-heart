import Core
import UIKit

/// The paths and paints of `artwork`, built once and drawn in the artwork's own units, so a view
/// or an animated layer can place it with its own transform.
@MainActor
final class ArtworkPainter {
    private struct Drawn {
        let path: CGPath
        let evenOdd: Bool
        let fill: Artwork.Fill?
        let stroke: UIColor?
        let strokeWidth: CGFloat
    }

    private let artwork: Artwork
    private let theme: Theme
    private let drawn: [Drawn]

    init(_ artwork: Artwork, theme: Theme) {
        self.artwork = artwork
        self.theme = theme
        drawn = artwork.shapes.map { shape in
            var path = PathSink()
            // The artwork's paths are written in code and checked by Core's tests.
            try? PathData.draw(shape.d, into: &path)
            return Drawn(
                path: path.path,
                evenOdd: shape.evenOdd,
                fill: shape.fill,
                stroke: shape.stroke.map(theme.color),
                strokeWidth: CGFloat(shape.strokeWidth)
            )
        }
    }

    /// Draws the artwork with its origin at the context's origin, at `alpha` from 0 (not drawn)
    /// to 1. A part-transparent artwork is drawn as one layer, so its shapes fade together.
    func draw(in context: CGContext, alpha: CGFloat = 1) {
        if alpha <= 0 { return }
        context.saveGState()
        context.setAlpha(alpha)
        if alpha < 1 { context.beginTransparencyLayer(auxiliaryInfo: nil) }
        for shape in drawn {
            if let fill = shape.fill { paint(fill, shape, in: context) }
            if let stroke = shape.stroke {
                context.addPath(shape.path)
                context.setStrokeColor(stroke.cgColor)
                context.setLineWidth(shape.strokeWidth)
                context.setLineCap(.round)
                context.setLineJoin(.round)
                context.strokePath()
            }
        }
        if alpha < 1 { context.endTransparencyLayer() }
        context.restoreGState()
    }

    private func paint(_ fill: Artwork.Fill, _ shape: Drawn, in context: CGContext) {
        context.addPath(shape.path)
        switch fill {
        case .solid(let color):
            context.setFillColor(theme.color(color).cgColor)
            context.fillPath(using: shape.evenOdd ? .evenOdd : .winding)
        case .linear(let x1, let y1, let x2, let y2, let colors, let offsets):
            context.saveGState()
            context.clip(using: shape.evenOdd ? .evenOdd : .winding)
            let gradient = CGGradient(
                colorsSpace: CGColorSpaceCreateDeviceRGB(),
                colors: colors.map { theme.color($0).cgColor } as CFArray,
                locations: offsets.map { CGFloat($0) }
            )
            if let gradient {
                context.drawLinearGradient(
                    gradient,
                    start: CGPoint(x: CGFloat(x1), y: CGFloat(y1)),
                    end: CGPoint(x: CGFloat(x2), y: CGFloat(y2)),
                    options: [.drawsBeforeStartLocation, .drawsAfterEndLocation]
                )
            }
            context.restoreGState()
        }
    }
}

/// Builds a `CGPath` from path data.
private struct PathSink: PathData.Sink {
    let path = CGMutablePath()

    mutating func moveTo(_ x: Float, _ y: Float) { path.move(to: CGPoint(x: CGFloat(x), y: CGFloat(y))) }

    mutating func lineTo(_ x: Float, _ y: Float) { path.addLine(to: CGPoint(x: CGFloat(x), y: CGFloat(y))) }

    mutating func cubicTo(_ x1: Float, _ y1: Float, _ x2: Float, _ y2: Float, _ x: Float, _ y: Float) {
        path.addCurve(
            to: CGPoint(x: CGFloat(x), y: CGFloat(y)),
            control1: CGPoint(x: CGFloat(x1), y: CGFloat(y1)),
            control2: CGPoint(x: CGFloat(x2), y: CGFloat(y2))
        )
    }

    mutating func close() { path.closeSubpath() }
}
