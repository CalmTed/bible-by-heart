/// How long a refused request rests: long enough to spare a server that refuses, and nobody waits for hours.
public let requestPauseMs: Int64 = 60_000

/// What a fetch of one key found.
public enum Fetched<V> {
    case found(V)

    /// There is no such value, and asking again will not change that.
    case notFound

    /// No value for now: offline, the server refused or answered unreadably. For the log.
    case unavailable(String)
}

/// A wait for something fetched; `cancel` it when nothing wants it any more.
public final class TextWait {
    private let onCancel: () -> Void

    init(_ onCancel: @escaping () -> Void) { self.onCancel = onCancel }

    public func cancel() { onCancel() }
}

/// Values that have to be fetched, asked for by screens under a key. Each key is fetched once at a
/// time however many ask for it, and a value that has arrived is remembered for as long as the
/// process lives, so asking again costs nothing.
///
/// Keys asked for are handed to `fetch` together: those asked before `later` runs its block go in
/// one call, so a server that answers many keys at once is asked once. `fetch` works on a worker
/// and answers each key it was handed on the main thread.
///
/// A key whose value cannot come now is fetched again on `retry` and, by itself, each time the
/// block handed to `afterPause` runs, while still waited for: a server that refused for now is not
/// asked at once, and not forgotten either. A key found to have no value is never asked for again.
/// Used on the main thread only.
public final class Requests<K: Hashable, V> {
    private final class Wait {
        let onValue: (V) -> Void
        let onMissing: () -> Void

        init(_ onValue: @escaping (V) -> Void, _ onMissing: @escaping () -> Void) {
            self.onValue = onValue
            self.onMissing = onMissing
        }
    }

    private let fetch: (_ keys: [K], _ onAnswer: @escaping (K, Fetched<V>) -> Void) -> Void
    private let later: (_ block: @escaping () -> Void) -> Void
    private let afterPause: (_ block: @escaping () -> Void) -> Void

    private var arrived: [K: V] = [:]
    private var notFound: Set<K> = []
    private var waiting: [K: [Wait]] = [:]
    /// The keys with a wait, in the order they were first waited for, so a retry asks in that order.
    private var waitOrder: [K] = []
    private var fetching: Set<K> = []

    /// Keys to fetch in the next call of `fetch`, in the order they were asked.
    private var queued: [K] = []

    /// Keys whose fetch was under way when `retry` was asked: fetched again if it ends without a value.
    private var retryAfter: Set<K> = []

    /// Whether a block handed to `afterPause` has not run yet.
    private var pausing = false

    public init(
        fetch: @escaping (_ keys: [K], _ onAnswer: @escaping (K, Fetched<V>) -> Void) -> Void,
        later: @escaping (_ block: @escaping () -> Void) -> Void = { $0() },
        afterPause: @escaping (_ block: @escaping () -> Void) -> Void = { _ in }
    ) {
        self.fetch = fetch
        self.later = later
        self.afterPause = afterPause
    }

    /// The value of `key` when it has arrived, else nil.
    public func value(_ key: K) -> V? { arrived[key] }

    /// Hands `onValue` the value of `key` once it arrives: at once when it has. Nil when `key` is
    /// known to have no value, so none will ever come; `onMissing` runs when that is found out
    /// while waiting.
    @discardableResult
    public func ask(_ key: K, onMissing: @escaping () -> Void = {}, onValue: @escaping (V) -> Void) -> TextWait? {
        if notFound.contains(key) { return nil }
        let wait = Wait(onValue, onMissing)
        let handle = TextWait { [weak self] in self?.remove(wait, from: key) }
        if let value = arrived[key] {
            onValue(value)
            return handle
        }
        if waiting[key] == nil { waitOrder.append(key) }
        waiting[key, default: []].append(wait)
        start(key)
        return handle
    }

    /// Fetches again the values that could not come before and are still waited for.
    public func retry() {
        for key in waitOrder where fetching.contains(key) { retryAfter.insert(key) }
        for key in waitOrder { start(key) }
    }

    private func remove(_ wait: Wait, from key: K) {
        guard var list = waiting[key] else { return }
        list.removeAll { $0 === wait }
        if list.isEmpty { stopWaiting(key) } else { waiting[key] = list }
    }

    private func stopWaiting(_ key: K) {
        waiting[key] = nil
        waitOrder.removeAll { $0 == key }
    }

    private func start(_ key: K) {
        guard fetching.insert(key).inserted else { return }
        queued.append(key)
        if queued.count == 1 { later { [weak self] in self?.send() } }
    }

    private func send() {
        guard !queued.isEmpty else { return }
        let keys = queued
        queued.removeAll()
        fetch(keys) { [weak self] key, answer in self?.answered(key, answer) }
    }

    private func answered(_ key: K, _ answer: Fetched<V>) {
        guard fetching.remove(key) != nil else { return }
        let again = retryAfter.remove(key) != nil
        switch answer {
        case .found(let value):
            arrived[key] = value
            let waits = waiting[key] ?? []
            stopWaiting(key)
            waits.forEach { $0.onValue(value) }
        case .notFound:
            notFound.insert(key)
            let waits = waiting[key] ?? []
            stopWaiting(key)
            waits.forEach { $0.onMissing() }
        case .unavailable:
            guard waiting[key] != nil else { return }
            if again { start(key) } else { retryAfterPause() }
        }
    }

    private func retryAfterPause() {
        guard !pausing else { return }
        pausing = true
        afterPause { [weak self] in
            self?.pausing = false
            self?.retry()
        }
    }
}
