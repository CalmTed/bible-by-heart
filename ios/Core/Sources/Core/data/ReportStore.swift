/// Reports from the report button that the API has not taken yet, never synced. Disk work: run
/// it on the task executor, through `Storage`.
public final class ReportStore {
    private let db: SqlDatabase

    init(_ db: SqlDatabase) { self.db = db }

    /// Keeps `report` until it is `remove`d.
    public func keep(_ report: Report) throws {
        try db.execute(
            "INSERT INTO reports (id, created_at, text, screen, app_version, android_version, email) VALUES (?, ?, ?, ?, ?, ?, ?)",
            [
                .text(report.id), .integer(report.createdAt), .text(report.text), .text(report.screen),
                .text(report.appVersion), .text(report.systemVersion), .of(report.email),
            ]
        )
    }

    /// The report written first of those waiting, or nil when none waits.
    public func oldest() throws -> Report? {
        guard let row = try db.query("SELECT * FROM reports ORDER BY created_at, rowid LIMIT 1").first else { return nil }
        return Report(
            id: try row.string("id"),
            createdAt: try row.int64("created_at"),
            text: try row.string("text"),
            screen: try row.string("screen"),
            appVersion: try row.string("app_version"),
            systemVersion: try row.string("android_version"),
            email: try row.stringOrNil("email")
        )
    }

    public func remove(_ id: String) throws {
        try db.execute("DELETE FROM reports WHERE id = ?", [.text(id)])
    }
}
