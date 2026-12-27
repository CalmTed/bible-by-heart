import Core
import Foundation
import XCTest

final class TaskExecutorTest: XCTestCase {
    /// Stands in for the main queue: posted jobs wait here until the test runs them.
    private final class MainQueue: @unchecked Sendable {
        private let lock = NSLock()
        private let posted = DispatchSemaphore(value: 0)
        private var jobs: [TaskExecutor.Job] = []

        func post(_ job: @escaping TaskExecutor.Job) {
            lock.lock()
            jobs.append(job)
            lock.unlock()
            posted.signal()
        }

        /// The next posted job, waiting up to five seconds for one.
        func next() -> TaskExecutor.Job? {
            guard posted.wait(timeout: .now() + 5) == .success else { return nil }
            lock.lock()
            defer { lock.unlock() }
            return jobs.removeFirst()
        }

        var isEmpty: Bool {
            lock.lock()
            defer { lock.unlock() }
            return jobs.isEmpty
        }
    }

    /// A value the work and the test both touch.
    private final class Box<T>: @unchecked Sendable {
        private let lock = NSLock()
        private var stored: T

        init(_ value: T) { stored = value }

        var value: T {
            get {
                lock.lock()
                defer { lock.unlock() }
                return stored
            }
            set {
                lock.lock()
                stored = newValue
                lock.unlock()
            }
        }
    }

    private struct DiskGone: Error, Equatable {}

    private let mainQueue = MainQueue()
    private let worker = DispatchQueue(label: "test-worker")
    /// True while the worker runs a job the executor gave it.
    private let insideWorker = Box(false)
    private lazy var executor = TaskExecutor(
        background: { [worker, insideWorker] job in
            worker.async {
                insideWorker.value = true
                job()
                insideWorker.value = false
            }
        },
        postToMain: { [mainQueue] job in mainQueue.post(job) }
    )

    private func runNextOnMain(file: StaticString = #filePath, line: UInt = #line) {
        guard let job = mainQueue.next() else { return XCTFail("nothing was posted to the main thread", file: file, line: line) }
        job()
    }

    private func drainWorker() {
        worker.sync {}
    }

    func testWorkRunsOnTheBackgroundExecutor() {
        let ranInsideWorker = Box(false)
        let insideWorker = insideWorker
        executor.run({ ranInsideWorker.value = insideWorker.value }, onResult: { _ in })
        runNextOnMain()
        XCTAssertTrue(ranInsideWorker.value)
    }

    func testResultIsDeliveredOnlyThroughTheMainThread() {
        let delivered = Box<Int?>(nil)
        executor.run({ 6 * 7 }, onResult: { delivered.value = try? $0.get() })
        drainWorker()
        XCTAssertNil(delivered.value, "delivered before the main thread ran it")
        runNextOnMain()
        XCTAssertEqual(42, delivered.value)
    }

    func testAnErrorInTheWorkIsDeliveredAsFailure() {
        let delivered = Box<DiskGone?>(nil)
        executor.run(
            { () throws -> Int in throw DiskGone() },
            onResult: { result in
                if case .failure(let error) = result { delivered.value = error as? DiskGone }
            })
        runNextOnMain()
        XCTAssertEqual(DiskGone(), delivered.value)
    }

    func testCancelBeforeTheWorkStartsSkipsTheWork() {
        let gate = DispatchSemaphore(value: 0)
        worker.async { gate.wait() }
        let workRan = Box(false)
        let task = executor.run({ workRan.value = true }, onResult: { _ in })
        task.cancel()
        gate.signal()
        drainWorker()
        XCTAssertFalse(workRan.value)
        XCTAssertTrue(mainQueue.isEmpty)
    }

    func testCancelAfterTheWorkFinishedDropsTheResult() {
        let delivered = Box(false)
        let task = executor.run({ 1 }, onResult: { _ in delivered.value = true })
        drainWorker()
        task.cancel()
        runNextOnMain()
        XCTAssertFalse(delivered.value)
    }

    func testResultsArriveInTheOrderTheWorkFinished() {
        let delivered = Box<[Int]>([])
        executor.run({ 1 }, onResult: { delivered.value.append((try? $0.get()) ?? -1) })
        executor.run({ 2 }, onResult: { delivered.value.append((try? $0.get()) ?? -1) })
        runNextOnMain()
        runNextOnMain()
        XCTAssertEqual([1, 2], delivered.value)
    }
}
