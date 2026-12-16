/// Turns between neighbouring items, such as days or months, with a sideways drag. The item in
/// sight follows the finger; past the last item on either side it moves a third as far and comes
/// back. On release it turns when the finger has carried it, or flicked it, more than halfway and
/// there is an item that way (`can`); otherwise it settles back. A turn slides the item out on the
/// move spring, then `turn` swaps in its neighbour, which settles into place on the same spring
/// keeping the speed. Forward is the next item, reached by moving the finger to the left.
///
/// `place` hears where the item in sight is, in points from its place, on every change. With
/// `besideShown` the neighbour is drawn beside it (`place`'s offset plus or minus `width`) and
/// slides in as the finger drags; without it the neighbour comes in from the far side once the
/// item is out.
///
/// `width` is how far a turn moves, in points. Used on the main thread only.
public final class SideTurn {
    private let width: () -> Float
    private let besideShown: Bool
    private let can: (_ forward: Bool) -> Bool
    private let place: (_ offset: Float) -> Void
    private let turn: (_ forward: Bool) -> Void

    /// The direction of a turn under way, until its item has slid out; nil when none is.
    private var turning: Bool?

    /// What the turn under way does in place of `turn`, given to `go`; a finger catching the turn drops it.
    private var instead: (() -> Void)?

    /// The item settles by itself, with no resistance: a swapped-in item, whose own neighbours may
    /// not be known yet, or one settling back from where a resisted drag left it. A new touch on
    /// the item at rest ends it.
    private var free = false

    /// The offset when the finger took the item.
    private var dragStart: Float = 0

    private let clock: FrameClock
    private lazy var offset = AnimatedValue(clock: clock, initial: 0, threshold: Self.edge) { [weak self] in self?.onChange($0) }

    public init(
        clock: FrameClock,
        width: @escaping () -> Float,
        besideShown: Bool,
        can: @escaping (_ forward: Bool) -> Bool,
        place: @escaping (_ offset: Float) -> Void,
        turn: @escaping (_ forward: Bool) -> Void
    ) {
        self.width = width
        self.besideShown = besideShown
        self.can = can
        self.place = place
        self.turn = turn
        self.clock = clock
    }

    /// Where the item in sight is, in points from its place.
    public var shown: Float { visible(offset.value) }

    /// A finger takes the item, wherever it is, even mid-turn.
    public func began() {
        if !offset.isAnimating { free = false }
        instead = nil
        turning = nil
        offset.stop()
        dragStart = offset.value
    }

    /// The finger has moved `translation` points sideways since it took the item.
    public func dragged(_ translation: Float) { offset.snapTo(dragStart + translation) }

    /// The finger lets go, moving at `velocity` points a second.
    public func released(_ velocity: Float) { settle(velocity) }

    /// Turns to the next item (`forward`) or the one before, as a release past halfway would;
    /// nothing when there is none. With `instead` the turn slides that way whatever `can` says and
    /// runs `instead` in place of `turn`, for example to go to a day picked further away.
    public func go(forward: Bool, instead: (() -> Void)? = nil) {
        if instead == nil && !can(forward) { return }
        if width() <= 0 {
            if let instead { instead() } else { turn(forward) }
            return
        }
        self.instead = instead
        slideOut(forward, offset.velocity)
    }

    private func settle(_ velocity: Float) {
        instead = nil
        let w = width()
        let flung = offset.value + velocity * Motion.flingSeconds
        let forward = flung < 0
        if w > 0 && abs(flung) > w / 2 && can(forward) {
            slideOut(forward, velocity)
        } else {
            turning = nil
            // Settles from where the item is seen, so a resisted drag does not jump back out.
            let seen = visible(offset.value)
            free = true
            if seen != offset.value { offset.snapTo(seen) }
            offset.animateTo(0, spring: Motion.move, startVelocity: velocity)
        }
    }

    private func slideOut(_ forward: Bool, _ velocity: Float) {
        turning = forward
        offset.animateTo(forward ? -width() : width(), spring: Motion.move, startVelocity: velocity)
    }

    private func onChange(_ value: Float) {
        let w = width()
        if let forward = turning, forward ? value <= -w + Self.edge : value >= w - Self.edge {
            turning = nil
            free = true
            let instead = self.instead
            self.instead = nil
            if let instead { instead() } else { turn(forward) }
            // The neighbour takes over where it is seen: beside the item, or on the far side.
            let shift = besideShown ? w : 2 * w
            let speed = offset.velocity
            offset.snapTo(forward ? value + shift : value - shift)
            offset.animateTo(0, spring: Motion.move, startVelocity: speed)
            return
        }
        place(visible(value))
    }

    /// Past the last item on either side the item moves a third as far as the finger.
    private func visible(_ raw: Float) -> Float {
        if free || turning != nil { return raw }
        if raw < 0 && !can(true) { return raw / Motion.dragResistance }
        if raw > 0 && !can(false) { return raw / Motion.dragResistance }
        return raw
    }

    /// How close to fully out, in points, an item counts as out.
    private static let edge: Float = 0.5
}
