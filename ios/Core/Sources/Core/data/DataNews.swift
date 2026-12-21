/// Tells every screen that shows stored data that it changed from outside the screen, as when a sync
/// wrote what another phone changed. Each open screen then reads its data again, as it does each time
/// it comes back into view. A training going on does not follow it, so it is never disturbed.
public final class DataNews: News, @unchecked Sendable {
    /// The one of this process.
    public static let shared = DataNews()
}
