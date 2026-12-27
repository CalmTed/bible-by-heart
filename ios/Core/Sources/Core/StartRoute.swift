import Foundation

/// Where the app opens when there is no saved stack to restore: the old app's data is moved
/// first, so a person coming from it lands home with their passages; a person with no passages
/// starts at onboarding. A person whose old data could not be moved is told so calmly, and the
/// move is tried again on the next start. A person of whose old data only the daily copy could be
/// moved is told from when that copy is, on every start until they go on from the note.
public enum StartRoute {
    public enum Route: Equatable, Sendable {
        case onboarding
        case home
        /// The old app's data is there but was not moved; `reason` says why, for a report.
        case moveMissed(reason: String)
        /// Only the old app's daily copy could be moved: `copiedAt` is when it was last changed,
        /// nil if never; `reason` says why the newer data could not be read, for a report.
        case movedFromCopy(copiedAt: Int64?, reason: String)
    }

    /// Moves the old app's data from `oldFolders`, then finds where to open. Disk work: run it
    /// through `Storage`.
    public static func find(_ parts: Storage.Parts, oldFolders: [URL], now: Int64) throws -> Route {
        let move = OldAppMove.run(parts, oldFolders: oldFolders, now: now)
        if case .missed(let reason) = move { return .moveMissed(reason: cut(reason)) }
        if case .moved(_, let skipped, let copiedAt) = move, move.fromCopy {
            return .movedFromCopy(copiedAt: copiedAt, reason: cut(skipped ?? ""))
        }
        // A note left without going on (the app closed meanwhile) comes back; why the newer
        // data could not be read is known only on the start that moved it.
        if let copiedAt = try parts.device.oldAppCopiedAt(), try parts.device.copyNoteSeenAt() == nil {
            return .movedFromCopy(copiedAt: copiedAt, reason: "")
        }
        return try parts.passages.isEmpty() ? .onboarding : .home
    }

    /// The route `find` found. When the store cannot be read at all, the person goes home rather
    /// than to onboarding: they may well have passages, and onboarding would ask them to start over.
    public static func of(_ found: Result<Route, any Error>) -> Route {
        (try? found.get()) ?? .home
    }

    /// A reason for a report, from what made finding the route fail.
    public static func reasonOf(_ error: any Error) -> String { cut(OldAppStorage.describe(error)) }

    /// The longest reason kept: it travels in the saved stack and in a report the person reads.
    public static let maxReason = 1000

    private static func cut(_ reason: String) -> String { String(reason.prefix(maxReason)) }
}
