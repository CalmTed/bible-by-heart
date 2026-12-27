import Foundation

/// When the phone syncs with its account, and what the settings row shows of it (`state`, told
/// through `news`). It syncs by itself only once the person agreed (`SyncChoice.on`); one sync at a
/// time: asked while one runs, it runs once more after it, and every caller of `now` hears the end
/// of the run that included its ask.
///
/// Used on the main thread only: `run` calls back there, with how many tests of the history are
/// still to come as they come, and stops before its next call once `goesOn`, asked on any thread, says
/// no: the person turned sync off meanwhile. `later` runs its work there after a delay. `keepSyncedAt` stores
/// the time of a sync that went to the end.
public final class SyncDriver: @unchecked Sendable {
    public typealias Ended = @Sendable (AccountResult<Bool>) -> Void

    public typealias GoesOn = @Sendable () -> Bool

    /// How long after a change a sync waits for the next one, in milliseconds.
    public static let soonMs: Int64 = 5_000

    public let news = News()
    public private(set) var state = SyncState()

    private let run: (_ goesOn: @escaping GoesOn, _ onHistoryLeft: @escaping @Sendable (Int64) -> Void, _ onEnded: @escaping Ended) -> Void
    private let later: (_ delayMs: Int64, _ work: @escaping @Sendable () -> Void) -> Void
    private let clock: () -> Int64
    private let keepSyncedAt: (Int64) -> Void
    private var waiting: [Ended] = []
    private var again = false
    private var soonAsk = 0

    /// The run going on; nil while none does.
    private var current: Run?

    private final class Run: @unchecked Sendable {
        private let lock = NSLock()
        private var on = true

        var goesOn: Bool { lock.withLock { on } }

        func stop() { lock.withLock { on = false } }
    }

    public init(
        run:
            @escaping (_ goesOn: @escaping GoesOn, _ onHistoryLeft: @escaping @Sendable (Int64) -> Void, _ onEnded: @escaping Ended) -> Void,
        later: @escaping (_ delayMs: Int64, _ work: @escaping @Sendable () -> Void) -> Void,
        clock: @escaping () -> Int64,
        keepSyncedAt: @escaping (Int64) -> Void
    ) {
        self.run = run
        self.later = later
        self.clock = clock
        self.keepSyncedAt = keepSyncedAt
    }

    /// Shows what is stored: the person's `choice` and the time of the last sync; a run going on
    /// stays. A choice that agrees now, as when the app starts, syncs. A read that began before the
    /// last sync ended never takes its time back; a choice forgotten at sign-out forgets it.
    public func load(_ choice: SyncChoice?, syncedAt: Int64?) {
        let agreedBefore = state.agreed
        var next = state
        next.choice = choice
        next.lastAt = choice == nil ? syncedAt : [state.lastAt, syncedAt].compactMap { $0 }.max()
        if choice != state.choice {
            next.problem = nil
            next.detail = nil
        }
        show(next)
        if !agreedBefore { ask() }
    }

    /// The person answered the question, or turned sync off; agreeing syncs at once, and a run going on stops when not.
    public func choose(_ choice: SyncChoice) {
        if choice != .on { current?.stop() }
        var next = state
        next.choice = choice
        next.problem = nil
        next.detail = nil
        show(next)
        ask()
    }

    /// The history was removed from this phone: the next sync brings all of it, and until it has, the stats say it is coming.
    public func historyRemoved() {
        var next = state
        next.lastAt = nil
        show(next)
    }

    /// Syncs now when the person agreed: on opening the app, the network back, after a training.
    public func ask() {
        if state.agreed { start(nil) }
    }

    /// As `ask`, a few seconds after the last of several changes made one after another.
    public func soon() {
        soonAsk += 1
        let mine = soonAsk
        later(Self.soonMs) { [self] in if mine == soonAsk { ask() } }
    }

    /// Syncs now, agreed or not, and tells `onEnded` how it ended: the developer's row.
    public func now(_ onEnded: @escaping Ended) { start(onEnded) }

    private func start(_ onEnded: Ended?) {
        if let onEnded { waiting.append(onEnded) }
        if state.running {
            again = true
            return
        }
        again = false
        let ending = waiting
        waiting = []
        var next = state
        next.running = true
        next.historyLeft = nil
        show(next)
        let mine = Run()
        current = mine
        run(
            { mine.goesOn },
            { [self] left in
                guard state.running else { return }
                var next = state
                next.historyLeft = left
                show(next)
            }
        ) { [self] outcome in ended(outcome, ending, wentOn: mine.goesOn) }
    }

    private func ended(_ outcome: AccountResult<Bool>, _ ending: [Ended], wentOn: Bool) {
        current = nil
        var done = false
        if case .done = outcome { done = true }
        let now = clock()
        if done { keepSyncedAt(now) }
        var next = state
        next.running = false
        next.historyLeft = nil
        if done { next.lastAt = now }
        next.problem = wentOn ? SyncProblem.of(outcome) : nil
        next.detail = next.problem == nil ? nil : SyncDetail.of(outcome)
        show(next)
        ending.forEach { $0(outcome) }
        if !waiting.isEmpty { start(nil) } else if again { ask() }
    }

    private func show(_ next: SyncState) {
        if next == state { return }
        state = next
        news.tell()
    }
}
