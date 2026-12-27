import Foundation

/// Runs work off the main thread and hands its result back on the main thread, so disk and
/// network never block drawing. The result arrives as a `Result`: an error thrown by the work
/// becomes a failure.
///
/// `run` and `Task.cancel` are called on the main thread. Because the cancelled check and the
/// delivery both happen on the main thread, a task cancelled there never delivers afterwards.
public final class TaskExecutor: Sendable {
    public typealias Job = @Sendable () -> Void

    private let background: @Sendable (@escaping Job) -> Void
    private let postToMain: @Sendable (@escaping Job) -> Void

    public init(
        background: @escaping @Sendable (@escaping Job) -> Void,
        postToMain: @escaping @Sendable (@escaping Job) -> Void
    ) {
        self.background = background
        self.postToMain = postToMain
    }

    @discardableResult
    public func run<T: Sendable>(
        _ work: @escaping @Sendable () throws -> T,
        onResult: @escaping @Sendable (Result<T, any Error>) -> Void
    ) -> Task {
        let task = Task()
        let postToMain = postToMain
        background {
            if task.isCancelled { return }
            let result = Result { try work() }
            postToMain {
                if !task.isCancelled { onResult(result) }
            }
        }
        return task
    }

    /// A handle to stop a result from being delivered, for example when its screen closes.
    public final class Task: @unchecked Sendable {
        private let lock = NSLock()
        private var cancelled = false

        fileprivate init() {}

        public var isCancelled: Bool {
            lock.lock()
            defer { lock.unlock() }
            return cancelled
        }

        /// Skips the work if it has not started and drops its result if it has.
        public func cancel() {
            lock.lock()
            cancelled = true
            lock.unlock()
        }
    }

    /// The executor the app uses: the system's background-priority workers and the main queue.
    /// The system keeps the worker count low, leaving an old phone's cores for drawing.
    public static func forApp() -> TaskExecutor {
        TaskExecutor(
            background: { DispatchQueue.global(qos: .utility).async(execute: $0) },
            postToMain: { DispatchQueue.main.async(execute: $0) }
        )
    }
}
