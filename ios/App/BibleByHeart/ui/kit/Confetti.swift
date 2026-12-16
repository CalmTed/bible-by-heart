import Core
import UIKit

/// A layer over a screen that bursts confetti in the theme's colors. It takes no touches, so what
/// is under it works while the pieces fly, and it draws only while a burst is in the air.
@MainActor
final class Confetti: UIView {
    private struct Piece {
        var x: CGFloat
        var y: CGFloat
        var speedX: CGFloat
        var speedY: CGFloat
        var angle: CGFloat
        let spin: CGFloat
        let width: CGFloat
        let height: CGFloat
        let color: UIColor
        var age: CGFloat = 0
    }

    private let clock: FrameClock
    private let colors: [UIColor]
    private var pieces: [Piece] = []
    private var lastFrame: Int64 = 0
    private lazy var frameListener = FrameClock.Listener { [weak self] now in self?.onFrame(now) }

    init(theme: Theme, clock: FrameClock) {
        self.clock = clock
        let p = theme.palette
        colors = [p.gradientTop, p.gradientBottom, p.accent, p.attention].map(theme.color)
        super.init(frame: .zero)
        isUserInteractionEnabled = false
        isAccessibilityElement = false
        isOpaque = false
        backgroundColor = .clear
    }

    required init?(coder: NSCoder) { nil }

    /// Throws `pieces` pieces up and out from (`x`, `y`), in this layer's points.
    func burst(x: CGFloat, y: CGFloat) {
        let idle = pieces.isEmpty
        for _ in 0..<Self.pieces {
            let direction = (-90 + Double.random(in: -1...1) * Self.spreadDegrees) * .pi / 180
            let speed = CGFloat(Motion.confettiSpeed) * (0.35 + 0.65 * CGFloat.random(in: 0..<1))
            let width = 5 + 5 * CGFloat.random(in: 0..<1)
            pieces.append(
                Piece(
                    x: x, y: y,
                    speedX: CGFloat(cos(direction)) * speed,
                    speedY: CGFloat(sin(direction)) * speed,
                    angle: CGFloat.random(in: 0..<360),
                    spin: CGFloat.random(in: -1...1) * Self.maxSpin,
                    width: width,
                    height: width * (0.4 + 0.3 * CGFloat.random(in: 0..<1)),
                    color: colors.randomElement() ?? .white
                ))
        }
        if idle {
            lastFrame = 0
            clock.add(frameListener)
        }
    }

    /// Throws a burst from where the finger touched `control`, or from its middle when no finger
    /// did; `control` lies in the same window as this layer.
    func burst(from control: PressControl) {
        let touch = control.touchPoint.take(width: Float(control.bounds.width), height: Float(control.bounds.height))
        let at = control.convert(CGPoint(x: CGFloat(touch.x), y: CGFloat(touch.y)), to: self)
        burst(x: at.x, y: at.y)
    }

    private func onFrame(_ now: Int64) {
        let seconds = lastFrame == 0 ? 0 : min(CGFloat(now - lastFrame) / 1e9, Self.maxStep)
        lastFrame = now
        step(seconds)
        setNeedsDisplay()
        if pieces.isEmpty { stop() }
    }

    private func step(_ seconds: CGFloat) {
        let drag = CGFloat(exp(-Double(Motion.confettiDrag) * Double(seconds)))
        let gravity = CGFloat(Motion.confettiGravity)
        let life = CGFloat(Motion.confettiLife)
        let bottom = bounds.height
        pieces = pieces.compactMap { piece in
            var piece = piece
            piece.age += seconds
            piece.speedX *= drag
            piece.speedY = piece.speedY * drag + gravity * seconds
            piece.x += piece.speedX * seconds
            piece.y += piece.speedY * seconds
            piece.angle += piece.spin * seconds
            return piece.age >= life || piece.y > bottom + piece.width ? nil : piece
        }
    }

    private func stop() {
        clock.remove(frameListener)
        lastFrame = 0
    }

    override func didMoveToWindow() {
        super.didMoveToWindow()
        if window == nil {
            pieces.removeAll()
            stop()
            setNeedsDisplay()
        }
    }

    override func draw(_ rect: CGRect) {
        guard let context = UIGraphicsGetCurrentContext() else { return }
        let life = CGFloat(Motion.confettiLife)
        let fadeFrom = life * (1 - CGFloat(Motion.confettiFade))
        for piece in pieces {
            let fade = min(max((life - piece.age) / (life - fadeFrom), 0), 1)
            context.saveGState()
            context.translateBy(x: piece.x, y: piece.y)
            context.rotate(by: piece.angle * .pi / 180)
            // Turning about its long side, a piece looks narrower and wider as it falls.
            let turn = CGFloat(cos(Double(piece.angle) * 2 * .pi / 180))
            context.setFillColor(piece.color.withAlphaComponent(fade).cgColor)
            context.fill(
                CGRect(x: -piece.width / 2, y: -piece.height * turn / 2, width: piece.width, height: piece.height * turn).standardized)
            context.restoreGState()
        }
    }

    /// Pieces in one burst.
    static let pieces = 90

    /// How far from straight up a piece may leave, either way, in degrees.
    private static let spreadDegrees = 55.0

    /// The fastest a piece turns, in degrees per second.
    private static let maxSpin: CGFloat = 720

    /// The longest step one frame moves the pieces, in seconds, so a stalled frame does not throw them off.
    private static let maxStep: CGFloat = 0.05
}
