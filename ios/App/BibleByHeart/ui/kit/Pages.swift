import Core
import UIKit

/// Pages lying side by side, one in sight at a time. A sideways drag anywhere on them moves them
/// under the finger, resisting past the first and the last, and on release they settle on the
/// nearest page, or the next one when the finger flicks, on the move spring (`PageTurn`).
/// Vertical drags are left to the pages, so a page can scroll.
///
/// `onMove` hears the position on every frame of a move, in pages: 1.5 is halfway between the
/// second and the third. A page out of sight is hidden.
@MainActor
final class Pages: UIView, UIGestureRecognizerDelegate {
    private var pages: [UIView] = []

    /// The page the pages rest on, or are settling on.
    private(set) var current: Int

    /// Where the finger has taken the pages, in points, before the resistance past either end.
    private lazy var offset = AnimatedValue(clock: clock, initial: 0, threshold: 0.5) { [weak self] _ in self?.place() }
    private let clock: FrameClock
    private let pan = UIPanGestureRecognizer()

    /// The offset when the finger took the pages.
    private var dragStart: Float = 0

    var onMove: (Float) -> Void = { _ in }

    init(clock: FrameClock, first: Int = 0) {
        self.clock = clock
        current = first
        super.init(frame: .zero)
        clipsToBounds = true
        pan.delegate = self
        pan.addTarget(self, action: #selector(drag(_:)))
        addGestureRecognizer(pan)
    }

    required init?(coder: NSCoder) { nil }

    /// Where the pages are, in pages.
    var position: Float {
        let width = Float(bounds.width)
        return PageTurn.position(visible: PageTurn.visible(offset.value, width: width, count: pages.count), width: width, current: current)
    }

    func addPage(_ page: UIView) {
        pages.append(page)
        addSubview(page)
        setNeedsLayout()
    }

    /// Moves to the page `index` on the move spring.
    func go(_ index: Int) {
        current = min(max(index, 0), max(pages.count - 1, 0))
        offset.animateTo(-Float(current) * Float(bounds.width), spring: Motion.move)
    }

    private var laidOutWidth: CGFloat = 0

    override func layoutSubviews() {
        super.layoutSubviews()
        if bounds.width != laidOutWidth {
            laidOutWidth = bounds.width
            offset.snapTo(-Float(current) * Float(bounds.width))
        }
        place()
    }

    private func place() {
        let width = bounds.width
        let at = CGFloat(PageTurn.visible(offset.value, width: Float(width), count: pages.count))
        for (i, page) in pages.enumerated() {
            let x = CGFloat(i) * width + at
            page.frame = CGRect(x: x, y: 0, width: width, height: bounds.height)
            page.isHidden = width > 0 && abs(x) >= width
        }
        onMove(position)
    }

    @objc private func drag(_ recognizer: UIPanGestureRecognizer) {
        switch recognizer.state {
        case .began:
            offset.stop()
            dragStart = offset.value
        case .changed:
            offset.snapTo(dragStart + Float(recognizer.translation(in: self).x))
        case .ended, .cancelled, .failed:
            settle(velocity: recognizer.state == .ended ? Float(recognizer.velocity(in: self).x) : 0)
        default:
            break
        }
    }

    private func settle(velocity: Float) {
        guard let page = PageTurn.settle(offset: offset.value, velocity: velocity, width: Float(bounds.width), count: pages.count) else {
            return
        }
        current = page
        offset.animateTo(-Float(page) * Float(bounds.width), spring: Motion.move, startVelocity: velocity)
    }

    /// Only a drag more sideways than up or down moves the pages.
    override func gestureRecognizerShouldBegin(_ recognizer: UIGestureRecognizer) -> Bool {
        guard recognizer === pan else { return super.gestureRecognizerShouldBegin(recognizer) }
        let velocity = pan.velocity(in: self)
        return abs(velocity.x) > abs(velocity.y)
    }

    /// The back swipe from the screen's edge goes first: the pages move only once it is not one.
    func gestureRecognizer(_ recognizer: UIGestureRecognizer, shouldRequireFailureOf other: UIGestureRecognizer) -> Bool {
        recognizer === pan && other is UIScreenEdgePanGestureRecognizer
    }

    /// A page's own scrolling waits until the drag is known not to be sideways.
    func gestureRecognizer(_ recognizer: UIGestureRecognizer, shouldBeRequiredToFailBy other: UIGestureRecognizer) -> Bool {
        recognizer === pan && other.view is UIScrollView && other.view?.isDescendant(of: self) == true
    }
}
