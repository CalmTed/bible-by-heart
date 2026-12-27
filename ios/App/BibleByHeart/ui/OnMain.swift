/// A value made and used on the main thread only, carried through a worker's callback, which
/// comes back on the main thread, to be used there again: a closure or a queue that is not
/// Sendable.
struct OnMain<T>: @unchecked Sendable {
    let value: T

    init(_ value: T) { self.value = value }
}
