/// What a training session stores as it goes: each finished test, a step back, and its end.
public enum TrainingResults: Hashable, Sendable {
    /// A test answered right, with every error made on the way, as its entry.
    case done(HistoryEntry)

    /// A test left for the level below, as `entry`, its passage now `passage`.
    case steppedBack(entry: HistoryEntry, passage: Passage)

    /// The session over, finished or left, having trained the passages `passageIds`.
    case ended(passageIds: Set<String>)

    /// The log tag a result is kept under: its history entries under the history, a session's end
    /// under training.
    public var logTag: String {
        switch self {
        case .done, .steppedBack: Storage.historyTag
        case .ended: Storage.trainingTag
        }
    }

    /// The device-log event kept once the result is stored.
    public var logMessage: String {
        switch self {
        case .done: "test kept"
        case .steppedBack: "step back kept"
        case .ended: "session ended"
        }
    }

    /// Stores `result` at `now`: a test into the history, a step back with the passage's new
    /// levels, and at the end the levels each trained passage has earned. Disk work: run it
    /// through `Storage`.
    public static func store(_ parts: Storage.Parts, _ result: TrainingResults, now: Int64) throws {
        switch result {
        case .done(let entry):
            try parts.history.append(entry)
        case .steppedBack(let entry, let passage):
            try parts.inTransaction {
                try parts.history.append(entry)
                guard let saved = try parts.passages.get(passage.id) else { return }
                try parts.passages.save(SessionLevels.stepBack(saved, passage.level))
            }
        case .ended(let passageIds):
            let autoLevelUp = try parts.settings.read().autoLevelUp
            try parts.inTransaction {
                for id in passageIds {
                    guard let saved = try parts.passages.get(id) else { continue }
                    let history = try TrainingPlan.historyOf(parts.history, [saved])
                    let after = SessionLevels.afterSession(saved, history, autoLevelUp: autoLevelUp, now: now)
                    if after != saved { try parts.passages.save(after) }
                }
            }
        }
    }

    /// Stores results one after another, in the order they come, so a session's end sees every
    /// test stored before it. `store` runs one off the main thread and calls back on it once done.
    public final class Queue {
        private let serial = SerialQueue()
        private let store: (TrainingResults, _ onStored: @escaping () -> Void) -> Void

        public init(_ store: @escaping (TrainingResults, _ onStored: @escaping () -> Void) -> Void) {
            self.store = store
        }

        /// Stores `result` once the results before it are stored. Called on the main thread.
        public func add(_ result: TrainingResults) {
            serial.add { onDone in self.store(result, onDone) }
        }

        /// Runs `then` once every result added before it is stored, such as a summary read after a
        /// session's end. Called on the main thread; `then` runs on it too.
        public func whenStored(_ then: @escaping () -> Void) {
            serial.add { onDone in
                then()
                onDone()
            }
        }
    }
}
