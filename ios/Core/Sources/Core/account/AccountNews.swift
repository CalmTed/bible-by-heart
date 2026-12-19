import Foundation

/// Tells every place that shows the account that it changed: a sign-in, a sign-out, a deletion, a
/// new name. Each then reads the account again. It is told on the main thread, where the answers
/// of the account calls arrive.
public final class AccountNews: @unchecked Sendable {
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

    /// The account kept on this phone has changed.
    public func tell() {
        let now = lock.withLock {
            readers.removeAll { $0.following == nil }
            return readers.compactMap(\.following)
        }
        now.forEach { $0.read() }
    }
}
