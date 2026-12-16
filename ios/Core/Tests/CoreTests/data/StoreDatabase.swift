#if canImport(SQLite3) || canImport(WinSQLite3)
    import Core
    import Foundation

    /// The app's database in a new file for one test, on real sqlite.
    func newAppDatabase(_ name: String) throws -> SqlDatabase {
        try Database.open(try newDatabaseFile(name), schema: AppSchema.schema)
    }

    /// A new file in a new folder, for one test's database.
    func newDatabaseFile(_ name: String) throws -> URL {
        try newFolder(name).appendingPathComponent("app.db")
    }

    /// Opens a database file on sqlite, as the app does.
    let openSqlite: Storage.Open = { try SqliteDatabase($0) }

    /// Every row `sql` gives, each column as sqlite spells it in text; nil for null.
    func rows(_ db: SqlDatabase, _ sql: String, columns: [String]) throws -> [[String?]] {
        try db.query(sql).map { row in
            columns.map { column in
                switch row.columns[column] {
                case .some(.integer(let number)): String(number)
                case .some(.real(let number)): String(number)
                case .some(.text(let text)): text
                case .some(.null), .none: nil
                }
            }
        }
    }

    /// Runs every task at once on the calling thread, so a write is done before the next call reads it.
    let inlineExecutor = TaskExecutor(background: { $0() }, postToMain: { $0() })

    /// A result handed back by a storage call that ran at once.
    final class ResultBox<T>: @unchecked Sendable {
        var result: Result<T, any Error>?

        func get() throws -> T {
            guard let result else { throw FixtureError("the call did not answer at once") }
            return try result.get()
        }
    }

    /// What `work` gives over `storage`, whose executor runs at once.
    @discardableResult
    func read<T: Sendable>(_ storage: Storage, _ work: @escaping @Sendable (Storage.Parts) throws -> T) throws -> T {
        let box = ResultBox<T>()
        storage.run(work) { box.result = $0 }
        return try box.get()
    }

    /// What a storage call that answers at once handed back.
    func answer(_ start: (_ onResult: @escaping @Sendable (Result<Void, any Error>) -> Void) -> Void) -> Result<Void, any Error>? {
        let box = ResultBox<Void>()
        start { box.result = $0 }
        return box.result
    }
#endif
