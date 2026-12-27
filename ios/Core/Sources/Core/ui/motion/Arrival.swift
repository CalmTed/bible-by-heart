/// How long a view that came back into sight with its screen waits before it moves, so that what
/// changed meanwhile is seen changing, not hidden in the screen's own move. A view on the display for the
/// first time waits for nothing. `nowNanos` is the clock's time.
public struct Arrival {
    private let nowNanos: () -> Int64
    private var wasSeen = false
    private var restsAt: Int64?

    public init(nowNanos: @escaping () -> Int64) { self.nowNanos = nowNanos }

    /// The view came into a window.
    public mutating func arrived() {
        if wasSeen { restsAt = nowNanos() + Motion.afterEnterMs * Self.nanosPerMs }
        wasSeen = true
    }

    /// What is left of the wait, in milliseconds; 0 once the screen rests.
    public var waitMs: Int64 { restsAt.map { max(($0 - nowNanos()) / Self.nanosPerMs, 0) } ?? 0 }

    private static let nanosPerMs: Int64 = 1_000_000
}
