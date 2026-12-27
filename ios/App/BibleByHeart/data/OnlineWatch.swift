import Core
import Network

/// Calls `onOnline` on the main thread whenever the phone comes online (see `OnlineEdge`), also
/// when the app starts online, until it is let go.
@MainActor
final class OnlineWatch {
    private let monitor = NWPathMonitor()
    private let onOnline: () -> Void
    private var edge = OnlineEdge()

    init(onOnline: @escaping () -> Void) {
        self.onOnline = onOnline
        monitor.pathUpdateHandler = { [weak self] path in
            let reachable = path.status == .satisfied
            MainActor.assumeIsolated { self?.update(reachable: reachable) }
        }
        monitor.start(queue: .main)
    }

    private func update(reachable: Bool) {
        if edge.update(reachable: reachable) { onOnline() }
    }

    deinit {
        monitor.cancel()
    }
}
