import Foundation

/// Sends the reports waiting on the phone, oldest first, through `send`. A report leaves the
/// phone once the API has it, or once the API has said it never will; the first report that has
/// to wait stops the round, because the next ones would wait for the same reason (offline, or the
/// API's limit on reports).
///
/// One round runs at a time: a round asked for while another runs is skipped, and the running
/// one also sends the reports written meanwhile, because it reads the oldest waiting report
/// afresh each time.
public final class ReportQueue: @unchecked Sendable {
    private let send: @Sendable (Report) -> ReportSender.Outcome
    private let log: @Sendable (String) -> Void
    private let lock = NSLock()
    private var running = false

    public init(send: @escaping @Sendable (Report) -> ReportSender.Outcome, log: @escaping @Sendable (String) -> Void = { print($0) }) {
        self.send = send
        self.log = log
    }

    /// Sends the `oldest` waiting report and `remove`s it by id, until none waits or one has to
    /// wait. Blocks: run it on the task executor. Returns how many reports the API took.
    @discardableResult
    public func sendWaiting(oldest: () throws -> Report?, remove: (String) throws -> Void) throws -> Int {
        guard start() else { return 0 }
        defer { lock.withLock { running = false } }
        var taken = 0
        var tried = Set<String>()
        while let report = try oldest() {
            // A report that is still there after it was removed would be sent forever.
            guard tried.insert(report.id).inserted else { throw InvalidValue("report \(report.id) is still waiting after it was removed") }
            switch send(report) {
            case .taken: taken += 1
            // Named by id and screen only: what the person wrote stays out of the log.
            case .refused: log("Report \(report.id) from \(report.screen) refused by the API, dropped")
            case .later: return taken
            }
            try remove(report.id)
        }
        return taken
    }

    /// Marks a round as running; false when one already runs.
    private func start() -> Bool {
        lock.withLock {
            if running { return false }
            running = true
            return true
        }
    }
}
