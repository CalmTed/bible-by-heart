/// The old app's rolling daily copy of its state. It was written at the first change a day or
/// more after the copy before, so anything the person did after the copy and lost with the
/// newer data happened within a day of it. A move from the copy keeps the day streak by
/// counting that time as trained.
public enum OldAppCopy {
    public static let dayMs: Int64 = 24 * 60 * 60 * 1000

    /// The time a streak counts as trained after a move from the copy: up to a day after the copy, never past the move.
    public static func keptSpan(copiedAt: Int64, movedAt: Int64) -> ClosedRange<Int64> {
        copiedAt...min(copiedAt + dayMs, max(copiedAt, movedAt))
    }
}
