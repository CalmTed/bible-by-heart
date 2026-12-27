/// Drives every running animation from the display's frames. Animations add themselves as
/// listeners while they move and remove themselves when they settle; the clock asks for a
/// frame only while it has listeners, so an idle screen costs nothing.
///
/// Used on the main thread only. `requestFrame` asks for one call of `doFrame` at the next
/// frame; `nowNanos` is the clock the frame times come from. The app's clock, on the display
/// link, is made in the UIKit layer.
public final class FrameClock {
    /// Called once per frame with the frame's time, in `nowNanos`'s time base. A listener is
    /// known by its identity, so the one added is the one removed.
    public final class Listener {
        fileprivate let onFrame: (Int64) -> Void

        public init(_ onFrame: @escaping (Int64) -> Void) {
            self.onFrame = onFrame
        }
    }

    private let requestFrame: () -> Void
    public let nowNanos: () -> Int64

    /// In the order they were added, each once.
    private var listeners: [Listener] = []
    private var frameRequested = false

    public init(requestFrame: @escaping () -> Void, nowNanos: @escaping () -> Int64) {
        self.requestFrame = requestFrame
        self.nowNanos = nowNanos
    }

    public func add(_ listener: Listener) {
        if !contains(listener) { listeners.append(listener) }
        if !frameRequested {
            frameRequested = true
            requestFrame()
        }
    }

    public func remove(_ listener: Listener) {
        listeners.removeAll { $0 === listener }
    }

    /// Runs one frame for the listeners present when it starts. A listener removed before its
    /// turn is skipped; a listener added during the frame waits for the next one, unless it was
    /// already present at the start and is only removed and added again before its turn.
    public func doFrame(_ frameTimeNanos: Int64) {
        frameRequested = false
        for listener in listeners where contains(listener) {
            listener.onFrame(frameTimeNanos)
        }
        if !listeners.isEmpty && !frameRequested {
            frameRequested = true
            requestFrame()
        }
    }

    private func contains(_ listener: Listener) -> Bool {
        listeners.contains { $0 === listener }
    }
}
