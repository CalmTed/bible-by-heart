/// Runs work one piece at a time, in the order it was added. Each piece gets the callback to call
/// once it is done, and the next piece starts then. `add` is called on the main thread.
public final class SerialQueue {
    /// The work waiting its turn, each calling back once it is done.
    private var waiting: [(_ onDone: @escaping () -> Void) -> Void] = []
    private var working = false

    public init() {}

    /// Runs `work` once the work added before it is done.
    public func add(_ work: @escaping (_ onDone: @escaping () -> Void) -> Void) {
        waiting.append(work)
        if !working { next() }
    }

    private func next() {
        guard !waiting.isEmpty else {
            working = false
            return
        }
        working = true
        let work = waiting.removeFirst()
        work { self.next() }
    }
}
