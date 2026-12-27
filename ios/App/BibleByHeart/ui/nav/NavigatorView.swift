import Core
import UIKit

/// The one root view of the app: it holds the view of the navigator's top screen, and during a
/// transition also the screen below it, shaded, with the top one sliding over it. Screens not on
/// the display stay out of the view tree, so they cost no layout, drawing or accessibility work,
/// while their views are kept by their `Screen`s.
///
/// Touches go to the top screen only, also while it is still moving in: the person never waits
/// for a transition to end. A screen that stops being the top stops taking touches.
@MainActor
final class NavigatorView: UIView, NavigatorDisplay {
    private lazy var host = Host(view: self)
    private lazy var stage = Stage(clock: clock, host: host)
    private let clock: FrameClock

    /// The way back from a screen put on the display, for its back arrow: nil for the stack's root.
    var wayBack: (Screen) -> (() -> Void)? = { _ in nil }

    /// Shades the screen below during a transition.
    fileprivate let scrim = UIView()

    init(clock: FrameClock) {
        self.clock = clock
        super.init(frame: .zero)
        scrim.backgroundColor = .black
        scrim.alpha = 0
        scrim.isHidden = true
        scrim.isUserInteractionEnabled = false
        addSubview(scrim)
    }

    required init?(coder: NSCoder) { nil }

    // The navigator is not bound to the main actor, though it runs only there.
    nonisolated func show(_ screen: Screen, opens: Bool) { MainActor.assumeIsolated { stage.show(screen, opens: opens) } }

    nonisolated func push(_ screen: Screen) { MainActor.assumeIsolated { stage.push(screen) } }

    nonisolated func pop(to: Screen) { MainActor.assumeIsolated { stage.pop(to: to) } }

    nonisolated func drag(to: Screen, share: Float) { MainActor.assumeIsolated { stage.drag(to: to, share: share) } }

    nonisolated func cancelDrag() { MainActor.assumeIsolated { stage.cancelDrag() } }

    /// A finger lands on the top screen only. On the part of the display the top screen has not
    /// reached yet it touches nothing, while the screen it lands on is already being left.
    override func hitTest(_ point: CGPoint, with event: UIEvent?) -> UIView? {
        guard let top = stage.top?.view() else { return nil }
        let inTop = convert(point, to: top)
        guard top.point(inside: inTop, with: event) else { return self }
        return top.hitTest(inTop, with: event) ?? self
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        // Every screen fills the display; offsets are transforms, so a transition running
        // through a size change follows the new width at once.
        for child in subviews {
            child.bounds = CGRect(origin: .zero, size: bounds.size)
            child.center = CGPoint(x: bounds.midX, y: bounds.midY)
        }
        host.replace()
    }

    // The stage is not bound to the main actor, though it runs only there: each call steps onto it.
    @MainActor
    private final class Host: StageHost {
        private unowned let view: NavigatorView
        private var placed: (over: Screen, under: Screen?, progress: Float)?

        init(view: NavigatorView) {
            self.view = view
        }

        nonisolated func attach(_ screen: Screen, below: Bool) { MainActor.assumeIsolated { attachNow(screen, below: below) } }

        private func attachNow(_ screen: Screen, below: Bool) {
            let child = screen.view()
            child.bounds = CGRect(origin: .zero, size: view.bounds.size)
            child.center = CGPoint(x: view.bounds.midX, y: view.bounds.midY)
            screen.setBack(view.wayBack(screen))
            if below { view.insertSubview(child, at: 0) } else { view.addSubview(child) }
            child.layoutIfNeeded()
            screen.restorePendingViews()
        }

        nonisolated func opened(_ screen: Screen) { MainActor.assumeIsolated { Entrance.open(screen) } }

        nonisolated func detach(_ screen: Screen) { MainActor.assumeIsolated { detachNow(screen) } }

        private func detachNow(_ screen: Screen) {
            let child = screen.view()
            child.transform = .identity
            for part in screen.parts() { part.transform = .identity }
            child.accessibilityElementsHidden = false
            child.isUserInteractionEnabled = true
            child.removeFromSuperview()
            if placed?.over === screen || placed?.under === screen { placed = nil }
        }

        nonisolated func place(over: Screen, under: Screen?, progress: Float) {
            MainActor.assumeIsolated { placeNow(over: over, under: under, progress: progress) }
        }

        private func placeNow(over: Screen, under: Screen?, progress: Float) {
            placed = (over, under, progress)
            let width = Float(view.bounds.width)
            let overView = over.view()
            overView.transform = CGAffineTransform(translationX: CGFloat(ScreenSlide.overOffset(progress, width: width)), y: 0)
            // A part keeps its own rise (Entrance) while it slides.
            for (i, part) in over.parts().enumerated() {
                part.transform = CGAffineTransform(
                    translationX: CGFloat(ScreenSlide.partOffset(progress, index: i, width: width)), y: part.transform.ty)
            }
            let scrim = view.scrim
            guard let under else {
                scrim.isHidden = true
                return
            }
            under.view().transform = CGAffineTransform(translationX: CGFloat(ScreenSlide.underOffset(progress, width: width)), y: 0)
            // The shade sits right above the screen below and under the one sliding over it.
            view.insertSubview(scrim, belowSubview: overView)
            scrim.frame = view.bounds
            scrim.isHidden = false
            scrim.alpha = CGFloat(ScreenSlide.scrimAlpha(progress))
        }

        nonisolated func focus(_ screen: Screen) { MainActor.assumeIsolated { focusNow(screen) } }

        private func focusNow(_ screen: Screen) {
            let top = screen.view()
            // A keyboard opened for a field on the screen being left would cover the next one.
            view.endEditing(true)
            for child in view.subviews where child !== view.scrim {
                let isTop = child === top
                child.accessibilityElementsHidden = !isTop
                child.isUserInteractionEnabled = isTop
            }
            UIAccessibility.post(notification: .screenChanged, argument: top)
        }

        func replace() {
            if let placed { placeNow(over: placed.over, under: placed.under, progress: placed.progress) }
        }
    }
}
