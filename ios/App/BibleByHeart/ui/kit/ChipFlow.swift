import Core
import UIKit

/// Lays its subviews out in rows, as `FlowRows` places them, with `gap` points between them
/// both ways; each is as wide as it wants, a row's width at most. Every choice stays in sight,
/// so any of them is one tap away. Its height follows its width.
///
/// With a `clock` a child that goes frees its place smoothly: the others glide to their new places and
/// the rows' height follows, on the move spring; one that goes on the way bends them on.
@MainActor
final class ChipFlow: UIView {
    /// Where a child has its place, and how far from it the child is while it glides there.
    @MainActor
    private final class Glide {
        var place: CGRect
        let x: AnimatedValue
        let y: AnimatedValue

        init(clock: FrameClock, view: UIView, place: CGRect) {
            self.place = place
            weak var glide: Glide?
            x = AnimatedValue(clock: clock, initial: 0, threshold: 0.5) { [weak view] _ in if let view { glide?.put(view) } }
            y = AnimatedValue(clock: clock, initial: 0, threshold: 0.5) { [weak view] _ in if let view { glide?.put(view) } }
            glide = self
        }

        /// By its center, as a press scales the view about it.
        func put(_ view: UIView) {
            view.center = CGPoint(x: place.midX + CGFloat(x.value), y: place.midY + CGFloat(y.value))
        }

        func start(from was: CGRect) {
            for (value, moved) in [(x, was.minX - place.minX), (y, was.minY - place.minY)] where moved != 0 || value.isAnimating {
                let speed = value.velocity
                value.snapTo(value.value + Float(moved))
                value.animateTo(0, spring: Motion.move, startVelocity: speed)
            }
        }
    }

    private let gap: Float
    private let clock: FrameClock?
    private var height: CGFloat = 0

    /// The children in sight, and the width their places are laid out in.
    private var glides: [ObjectIdentifier: Glide] = [:]
    private var placedWidth: CGFloat = -1

    /// The height taken on its way to the rows' own; nil until the first layout.
    private var tall: AnimatedValue?

    init(gap: Float, clock: FrameClock? = nil) {
        self.gap = gap
        self.clock = clock
        super.init(frame: .zero)
    }

    required init?(coder: NSCoder) { nil }

    override var intrinsicContentSize: CGSize { CGSize(width: UIView.noIntrinsicMetric, height: height) }

    override func layoutSubviews() {
        super.layoutSubviews()
        let shown = subviews.filter { !$0.isHidden }
        let width = bounds.width
        let sizes = shown.map { view -> CGSize in
            let wanted = view.intrinsicContentSize
            return CGSize(width: min(wanted.width, width), height: wanted.height)
        }
        let laid = FlowRows.place(
            sizes.map { FlowRows.Size(width: Float($0.width), height: Float($0.height)) },
            width: Float(width), gap: gap
        )
        let rtl = effectiveUserInterfaceLayoutDirection == .rightToLeft
        // A change is seen when it is laid out in the same width as before.
        let moves = clock != nil && window != nil && width == placedWidth && Entrance.moves
        placedWidth = width
        let kept = Set(shown.map { ObjectIdentifier($0) })
        glides = glides.filter { kept.contains($0.key) }
        for (i, view) in shown.enumerated() {
            let size = sizes[i]
            let x = CGFloat(laid.places[i].x)
            let place = CGRect(
                x: rtl ? width - x - size.width : x, y: CGFloat(laid.places[i].y),
                width: size.width, height: size.height
            )
            if let clock { glide(clock, view, to: place, moves: moves) } else { view.frame = place }
        }
        take(CGFloat(laid.height), moves: moves)
    }

    private func glide(_ clock: FrameClock, _ view: UIView, to place: CGRect, moves: Bool) {
        let id = ObjectIdentifier(view)
        view.bounds.size = place.size
        if moves, let glide = glides[id] {
            let was = glide.place
            glide.place = place
            if was.origin != place.origin { glide.start(from: was) }
            glide.put(view)
        } else {
            let glide = Glide(clock: clock, view: view, place: place)
            glides[id] = glide
            glide.put(view)
        }
    }

    /// Takes the rows' `full` height, on the move spring when it `moves`.
    private func take(_ full: CGFloat, moves: Bool) {
        guard moves, let tall else {
            self.tall?.stop()
            tall = clock.map { clock in
                AnimatedValue(clock: clock, initial: Float(full), threshold: 0.5) { [weak self] in self?.show(height: CGFloat(max($0, 0))) }
            }
            show(height: full)
            return
        }
        if CGFloat(tall.target) != full { tall.animateTo(Float(full), spring: Motion.move) }
    }

    private func show(height: CGFloat) {
        guard height != self.height else { return }
        self.height = height
        invalidateIntrinsicContentSize()
    }
}
