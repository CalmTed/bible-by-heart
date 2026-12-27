import Core
import QuartzCore

extension FrameClock {
    /// The clock the app uses: frames from the display link, which runs only while a frame is
    /// asked for. Frame times and `nowNanos` are in `CACurrentMediaTime`'s time base.
    @MainActor
    static func forApp() -> FrameClock {
        let link = DisplayLinkTarget()
        let clock = FrameClock(requestFrame: { link.request() }, nowNanos: { DisplayLinkTarget.nanos(CACurrentMediaTime()) })
        link.onFrame = { [weak clock] in clock?.doFrame($0) }
        return clock
    }
}

/// Owns the display link and pauses it between the frames asked for, so an idle screen costs
/// nothing.
@MainActor
private final class DisplayLinkTarget: NSObject {
    var onFrame: ((Int64) -> Void)?
    private var link: CADisplayLink?

    func request() {
        let link = self.link ?? makeLink()
        link.isPaused = false
    }

    private func makeLink() -> CADisplayLink {
        let link = CADisplayLink(target: self, selector: #selector(tick(_:)))
        link.isPaused = true
        link.add(to: .main, forMode: .common)
        self.link = link
        return link
    }

    @objc private func tick(_ link: CADisplayLink) {
        link.isPaused = true
        onFrame?(Self.nanos(link.targetTimestamp))
    }

    nonisolated static func nanos(_ seconds: CFTimeInterval) -> Int64 {
        Int64(seconds * 1_000_000_000)
    }
}
