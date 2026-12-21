import Foundation

/// Tells every place that follows it that something it shows changed, so each reads it again. It is
/// told on the main thread, where the answers of the calls that change it arrive.
public class News: @unchecked Sendable {
    /// A place that hears the news for as long as it keeps this.
    public final class Following: Sendable {
        fileprivate let read: @Sendable () -> Void

        fileprivate init(_ read: @escaping @Sendable () -> Void) { self.read = read }
    }

    private struct Reader { weak var following: Following? }

    private let lock = NSLock()
    private var readers: [Reader] = []

    public init() {}

    /// Runs `read` on each `tell` from now on, while the returned value is kept.
    public func follow(_ read: @escaping @Sendable () -> Void) -> Following {
        let following = Following(read)
        lock.withLock { readers.append(Reader(following: following)) }
        return following
    }

    /// What the followers show has changed.
    public func tell() {
        let now = lock.withLock {
            readers.removeAll { $0.following == nil }
            return readers.compactMap(\.following)
        }
        now.forEach { $0.read() }
    }
}
