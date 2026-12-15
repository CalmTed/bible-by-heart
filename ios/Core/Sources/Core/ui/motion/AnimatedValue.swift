/// One number that moves on a spring, such as a view's offset or scale. `onChange` receives
/// every new value; the owner applies it to a view.
///
/// Every animation is interruptible: `animateTo` while moving changes the target and keeps the
/// current value and velocity, so the motion bends toward the new target instead of jumping
/// or stopping. `snapTo` and `stop` end it on the spot.
///
/// `threshold` is the smallest change worth showing, in the value's own units (half a point
/// for an offset, a small fraction for a scale). The animation settles when the value is
/// within it of the target and moves less than it per frame at 60 frames per second.
///
/// Used on the main thread only.
public final class AnimatedValue {
    private let clock: FrameClock
    private let threshold: Float
    private let onChange: (Float) -> Void

    public private(set) var value: Float

    /// Units per second; zero when not animating.
    public private(set) var velocity: Float = 0

    public private(set) var target: Float

    public var isAnimating: Bool { running }

    private var spring: Spring?
    private var onEnd: (() -> Void)?
    private var lastFrameNanos: Int64 = 0
    private var running = false

    private lazy var listener = FrameClock.Listener { [weak self] in self?.onFrame($0) }

    /// `threshold` is positive.
    public init(clock: FrameClock, initial: Float, threshold: Float, onChange: @escaping (Float) -> Void) {
        precondition(threshold > 0, "threshold must be positive")
        self.clock = clock
        self.threshold = threshold
        self.onChange = onChange
        value = initial
        target = initial
    }

    /// Moves toward `target` on `spring`, starting at the current value with `startVelocity`
    /// (the current velocity unless given, for example a finger's speed on release).
    /// `onEnd` runs once when the value settles on the target; an animation that is
    /// interrupted by another `animateTo`, `snapTo` or `stop` never calls it.
    public func animateTo(
        _ target: Float,
        spring: Spring,
        startVelocity: Float? = nil,
        onEnd: (() -> Void)? = nil
    ) {
        self.target = target
        self.spring = spring
        self.onEnd = onEnd
        velocity = startVelocity ?? velocity
        if !running {
            running = true
            lastFrameNanos = clock.nowNanos()
            clock.add(listener)
        }
    }

    /// Jumps to `value` at rest, ending any animation.
    public func snapTo(_ value: Float) {
        stop()
        target = value
        if self.value != value {
            self.value = value
            onChange(value)
        }
    }

    /// Freezes the value where it is, ending any animation.
    public func stop() {
        if running {
            running = false
            clock.remove(listener)
        }
        velocity = 0
        target = value
        spring = nil
        onEnd = nil
    }

    private func onFrame(_ frameTimeNanos: Int64) {
        guard let spring else { return }
        // A frame time can be slightly earlier than the moment the animation started, because
        // the display's frame time is taken before the frame's work runs.
        let seconds = Double(max(frameTimeNanos - lastFrameNanos, 0)) / AnimatedValue.nanosPerSecond
        lastFrameNanos = max(lastFrameNanos, frameTimeNanos)
        let next = spring.step(value: value, velocity: velocity, target: target, seconds: seconds)
        let settled = abs(next.value - target) < threshold &&
            abs(next.velocity) < threshold * AnimatedValue.settleFramesPerSecond
        if settled {
            let end = onEnd
            running = false
            clock.remove(listener)
            self.spring = nil
            onEnd = nil
            velocity = 0
            if value != target {
                value = target
                onChange(target)
            }
            // onChange may have started a new animation, which interrupts this one.
            if !running { end?() }
        } else {
            velocity = next.velocity
            if value != next.value {
                value = next.value
                onChange(next.value)
            }
        }
    }

    private static let nanosPerSecond = 1_000_000_000.0
    private static let settleFramesPerSecond: Float = 60
}
