import Core
import UIKit

/// A picture that plays `effect` over itself on each tap; a new tap starts it again. `onTap` runs
/// as each play starts. The frames come from `clock` while it plays and stop when it is still.
/// The picture fills the view and keeps the artwork's own proportion, centered. Its maker names
/// it for VoiceOver.
@MainActor
final class TapArtworkView: UIControl {
    private let clock: FrameClock
    private let effect: TapEffect
    private let onTap: () -> Void
    private let base: ArtworkPainter
    private let layers: [ArtworkPainter]
    private lazy var frames = FrameClock.Listener { [weak self] now in self?.onFrame(now) }

    /// When the current play began, in the clock's time; nil until its first frame.
    private var startNanos: Int64?

    /// How far the current play has gone, 0 to 1; nil when the picture is still.
    private var progress: Float?

    init(clock: FrameClock, effect: TapEffect, theme: Theme, onTap: @escaping () -> Void) {
        self.clock = clock
        self.effect = effect
        self.onTap = onTap
        base = ArtworkPainter(effect.base, theme: theme)
        layers = effect.layers.map { ArtworkPainter($0.art, theme: theme) }
        super.init(frame: .zero)
        isOpaque = false
        backgroundColor = .clear
        contentMode = .redraw
        isAccessibilityElement = true
        accessibilityTraits = .image
        addTarget(self, action: #selector(tapped), for: .touchUpInside)
    }

    required init?(coder: NSCoder) { nil }

    @objc private func tapped() { play() }

    override func accessibilityActivate() -> Bool {
        play()
        return true
    }

    private func play() {
        onTap()
        startNanos = nil
        progress = 0
        clock.add(frames)
        setNeedsDisplay()
    }

    private func onFrame(_ now: Int64) {
        let start = startNanos ?? now
        startNanos = start
        let elapsed = Core.TapArtworkView.progressAt(start, now, durationMs: effect.durationMs)
        if elapsed >= 1 {
            progress = nil
            clock.remove(frames)
        } else {
            progress = elapsed
        }
        setNeedsDisplay()
    }

    override func didMoveToWindow() {
        super.didMoveToWindow()
        guard window == nil else { return }
        clock.remove(frames)
        progress = nil
        startNanos = nil
    }

    override func draw(_ rect: CGRect) {
        guard let context = UIGraphicsGetCurrentContext() else { return }
        let width = CGFloat(effect.width)
        let height = CGFloat(effect.height)
        let scale = min(bounds.width / width, bounds.height / height)
        context.saveGState()
        context.translateBy(x: (bounds.width - width * scale) / 2, y: (bounds.height - height * scale) / 2)
        context.scaleBy(x: scale, y: scale)
        if let t = progress {
            for (i, layer) in effect.layers.enumerated() where layer.behind { draw(layer, layers[i], t, in: context) }
            base.draw(in: context)
            for (i, layer) in effect.layers.enumerated() where !layer.behind { draw(layer, layers[i], t, in: context) }
        } else {
            base.draw(in: context)
        }
        context.restoreGState()
    }

    /// Turns, scales and moves one layer about its pivot, in the artwork's units, then draws it faded by its alpha.
    private func draw(_ layer: TapEffect.Layer, _ painter: ArtworkPainter, _ t: Float, in context: CGContext) {
        context.saveGState()
        context.translateBy(x: CGFloat(layer.x.at(t)), y: CGFloat(layer.y.at(t)))
        context.translateBy(x: CGFloat(layer.pivotX), y: CGFloat(layer.pivotY))
        context.rotate(by: CGFloat(layer.rotation.at(t)) * .pi / 180)
        context.scaleBy(x: CGFloat(layer.scaleX.at(t)), y: CGFloat(layer.scaleY.at(t)))
        context.translateBy(x: -CGFloat(layer.pivotX), y: -CGFloat(layer.pivotY))
        painter.draw(in: context, alpha: CGFloat(min(max(layer.alpha.at(t), 0), 1)))
        context.restoreGState()
    }
}
