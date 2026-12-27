import Foundation

/// Counts the records written on this phone that a sync sends: passages, tags, train modes and
/// settings. Tests are not counted: they sync after the training, never during it. What a sync
/// itself writes is not counted, as it goes through other calls.
public final class LocalWrites: @unchecked Sendable {
    private let lock = NSLock()
    private var counted: Int64 = 0

    public init() {}

    public var count: Int64 { lock.withLock { counted } }

    func add() { lock.withLock { counted += 1 } }
}
