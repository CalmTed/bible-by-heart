/// What puts the screens' views on the display for a `Stage`.
public protocol StageHost: AnyObject {
    associatedtype Screen: AnyObject

    /// Adds `screen`'s view above the views there, or below them when `below`.
    func attach(_ screen: Screen, below: Bool)

    /// `screen`, just attached, is opened: it comes on the display by a step of the person's.
    func opened(_ screen: Screen)

    /// Removes `screen`'s view and undoes everything `place` did to it.
    func detach(_ screen: Screen)

    /// Moves `over` to `progress` of the way in, and `under`, if there is one, beneath it.
    func place(over: Screen, under: Screen?, progress: Float)

    /// `screen` is now the one the user works with: it alone takes touches.
    func focus(_ screen: Screen)
}

/// Which screens are on the display and how far a transition between them has come. At rest one
/// screen is there; during a transition two: `over` slides in or out above `under` on one
/// spring, its progress running from 0 (off the edge) to 1 (in place).
///
/// Every transition can be turned around: going back while a screen comes in, or bringing a
/// screen in again while it leaves, bends the same spring toward the other end and keeps its
/// speed. A transition to a third screen settles the running one at once and starts from there.
///
/// The back gesture drags the top screen away with the finger (`drag`); letting go either
/// pops it (`pop`) or brings it back (`cancelDrag`), both at the finger's speed. A drag that
/// starts while the screens move catches them where they are.
///
/// Used on the main thread only.
public final class Stage<Host: StageHost> {
    public typealias Screen = Host.Screen

    private let clock: FrameClock
    private unowned let host: Host

    private var over: Screen?
    private var under: Screen?

    private lazy var progress = AnimatedValue(clock: clock, initial: 1, threshold: Stage.threshold) { [weak self] _ in
        self?.placeAll()
    }

    /// Whether the back gesture holds the top screen; `dragStart` is where it caught it.
    private var dragging = false
    private var dragStart: Float = 1
    private let dragVelocity = VelocityEstimator()

    /// `host` usually owns the stage, so the stage does not keep it.
    public init(clock: FrameClock, host: Host) {
        self.clock = clock
        self.host = host
    }

    /// The screen the user works with: where the running transition goes.
    public var top: Screen? { popping ? under : over }

    /// Whether the running transition takes `over` away. A screen the back gesture holds stays
    /// the top one until the gesture lets go, even pulled all the way out.
    private var popping: Bool {
        under != nil && !dragging && progress.target == 0
    }

    /// Shows `screen` at once, removing whatever else is on the display; it is opened when `opens`.
    public func show(_ screen: Screen, opens: Bool = true) {
        dragging = false
        progress.snapTo(1)
        for shown in [over, under].compactMap({ $0 }) where shown !== screen {
            host.detach(shown)
        }
        if over !== screen && under !== screen { attach(screen, below: false, opens: opens) }
        over = screen
        under = nil
        placeAll()
        host.focus(screen)
    }

    /// Brings `screen` in over the screen on top.
    public func push(_ screen: Screen) {
        if over == nil { return show(screen) }
        if popping && screen === over {
            host.focus(screen)
            progress.animateTo(1, spring: Motion.move, onEnd: { [weak self] in self?.settle() })
            return
        }
        settle()
        under = over
        over = screen
        attach(screen, below: false)
        host.focus(screen)
        progress.snapTo(0)
        progress.animateTo(1, spring: Motion.move, onEnd: { [weak self] in self?.settle() })
    }

    /// Takes the screen on top away, uncovering `to`.
    public func pop(to: Screen) {
        if under === to && !popping {
            host.focus(to)
            progress.animateTo(
                0, spring: Motion.move, startVelocity: releaseVelocity(),
                onEnd: { [weak self] in
                    self?.settle()
                })
            return
        }
        settle()
        if over == nil || over === to { return show(to) }
        under = to
        attach(to, below: true)
        host.focus(to)
        placeAll()
        progress.animateTo(0, spring: Motion.move, onEnd: { [weak self] in self?.settle() })
    }

    /// The back gesture holds the top screen `share` of the display's width further out than
    /// where it caught it, uncovering `to`, the screen below.
    public func drag(to: Screen, share: Float) {
        if !dragging {
            if under !== to || popping {
                settle()
                if over == nil || over === to { return }
                under = to
                attach(to, below: true)
            }
            progress.stop()
            dragging = true
            dragStart = progress.value
            dragVelocity.clear()
        }
        let value = min(max(dragStart - share, 0), 1)
        dragVelocity.add(timeNanos: clock.nowNanos(), position: value)
        progress.snapTo(value)
        placeAll()
    }

    /// The back gesture lets go without going back: the top screen returns to its place.
    public func cancelDrag() {
        if !dragging { return }
        progress.animateTo(
            1, spring: Motion.move, startVelocity: releaseVelocity(),
            onEnd: { [weak self] in
                self?.settle()
            })
    }

    /// The finger's speed as a drag lets go, in progress per second; without one, the spring's.
    private func releaseVelocity() -> Float {
        if !dragging { return progress.velocity }
        dragging = false
        return dragVelocity.velocity(nowNanos: clock.nowNanos())
    }

    /// Ends the running transition where it is going, leaving one screen at rest.
    private func settle() {
        let popped = popping
        dragging = false
        guard let leaving = under else { return }
        let staying: Screen
        if popped {
            staying = leaving
            if let over { host.detach(over) }
        } else {
            guard let over else { return }
            staying = over
            host.detach(leaving)
        }
        over = staying
        under = nil
        let moved = progress.value != 1
        progress.snapTo(1)
        if !moved { placeAll() }
    }

    /// Puts `screen` on the display, opened unless it only comes back as it stood.
    private func attach(_ screen: Screen, below: Bool, opens: Bool = true) {
        host.attach(screen, below: below)
        if opens { host.opened(screen) }
    }

    private func placeAll() {
        if let over { host.place(over: over, under: under, progress: progress.value) }
    }

    /// Under half a point on any screen narrower than 4000 points.
    private static var threshold: Float { 1 / 8000 }
}
