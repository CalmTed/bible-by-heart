#if canImport(SQLite3) || canImport(WinSQLite3)
    import Foundation
    #if canImport(SQLite3)
        import SQLite3
    #else
        import WinSQLite3
    #endif

    /// A database file opened through the system's sqlite: Apple's own on the phone and the Mac,
    /// Windows' own `winsqlite3` in the Windows tests, so both run the stores on real sqlite.
    public final class SqliteDatabase: SqlDatabase {
        private var handle: OpaquePointer?

        /// Nested `inTransaction` calls; the outermost one begins and ends sqlite's transaction.
        private var depth = 0

        /// A nested work failed, so the outermost transaction rolls back at its end.
        private var failed = false

        /// Opens `file`, creating it when missing.
        public init(_ file: URL) throws(DatabaseError) {
            var opened: OpaquePointer?
            let code = sqlite3_open_v2(Self.path(file), &opened, SQLITE_OPEN_READWRITE | SQLITE_OPEN_CREATE, nil)
            guard code == SQLITE_OK, let opened else {
                let message = opened.map { String(cString: sqlite3_errmsg($0)) } ?? "out of memory"
                sqlite3_close_v2(opened)
                throw .sqlite(code: code, message: message)
            }
            handle = opened
        }

        deinit { close() }

        public func version() throws(DatabaseError) -> Int {
            let rows = try query("PRAGMA user_version")
            guard let number = rows.first?.columns["user_version"], case .integer(let version) = number else {
                throw .sqlite(code: SQLITE_ERROR, message: "no user_version")
            }
            return Int(version)
        }

        public func setVersion(_ version: Int) throws(DatabaseError) {
            try execute("PRAGMA user_version = \(version)")
        }

        public func execute(_ sql: String, _ arguments: [SqlValue]) throws(DatabaseError) {
            let statement = try prepare(sql, arguments)
            defer { sqlite3_finalize(statement) }
            var code = sqlite3_step(statement)
            while code == SQLITE_ROW { code = sqlite3_step(statement) }
            guard code == SQLITE_DONE else { throw failure(code) }
        }

        public func query(_ sql: String, _ arguments: [SqlValue]) throws(DatabaseError) -> [SqlRow] {
            let statement = try prepare(sql, arguments)
            defer { sqlite3_finalize(statement) }
            let count = sqlite3_column_count(statement)
            let names = (0..<count).map { String(cString: sqlite3_column_name(statement, $0)) }
            var rows: [SqlRow] = []
            var code = sqlite3_step(statement)
            while code == SQLITE_ROW {
                var columns: [String: SqlValue] = [:]
                for index in 0..<count { columns[names[Int(index)]] = column(statement, index) }
                rows.append(SqlRow(columns))
                code = sqlite3_step(statement)
            }
            guard code == SQLITE_DONE else { throw failure(code) }
            return rows
        }

        public func inTransaction<T>(_ work: () throws -> T) throws -> T {
            if depth == 0 {
                try execute("BEGIN IMMEDIATE")
                failed = false
            }
            depth += 1
            let result: T
            do {
                result = try work()
            } catch {
                failed = true
                try end()
                throw error
            }
            try end()
            return result
        }

        /// Ends one level of `inTransaction`; the outermost commits, or rolls back after a failure.
        private func end() throws(DatabaseError) {
            depth -= 1
            guard depth == 0 else { return }
            if failed {
                failed = false
                // sqlite may have rolled back already on the failure itself, leaving none to end.
                try? execute("ROLLBACK")
            } else {
                do {
                    try execute("COMMIT")
                } catch {
                    try? execute("ROLLBACK")
                    throw error
                }
            }
        }

        public func writeCopy(to target: URL) throws(DatabaseError) {
            try execute("VACUUM INTO ?", [.text(Self.path(target))])
        }

        public func close() {
            guard let handle else { return }
            sqlite3_close_v2(handle)
            self.handle = nil
        }

        private func prepare(_ sql: String, _ arguments: [SqlValue]) throws(DatabaseError) -> OpaquePointer? {
            guard let handle else { throw .sqlite(code: SQLITE_MISUSE, message: "the database is closed") }
            var statement: OpaquePointer?
            let code = sqlite3_prepare_v2(handle, sql, -1, &statement, nil)
            guard code == SQLITE_OK else { throw failure(code) }
            for (offset, argument) in arguments.enumerated() {
                let index = Int32(offset + 1)
                let bound: Int32 =
                    switch argument {
                    case .null: sqlite3_bind_null(statement, index)
                    case .integer(let number): sqlite3_bind_int64(statement, index, number)
                    case .real(let number): sqlite3_bind_double(statement, index, number)
                    case .text(let text): sqlite3_bind_text(statement, index, text, -1, Self.transient)
                    }
                guard bound == SQLITE_OK else {
                    sqlite3_finalize(statement)
                    throw failure(bound)
                }
            }
            return statement
        }

        private func column(_ statement: OpaquePointer?, _ index: Int32) -> SqlValue {
            switch sqlite3_column_type(statement, index) {
            case SQLITE_INTEGER: return .integer(sqlite3_column_int64(statement, index))
            case SQLITE_FLOAT: return .real(sqlite3_column_double(statement, index))
            case SQLITE_NULL: return .null
            default:
                // Text, and a blob, which the app never writes, read as the text sqlite makes of it.
                guard let text = sqlite3_column_text(statement, index) else { return .text("") }
                let count = Int(sqlite3_column_bytes(statement, index))
                return .text(String(decoding: UnsafeBufferPointer(start: text, count: count), as: UTF8.self))
            }
        }

        private func failure(_ code: Int32) -> DatabaseError {
            .sqlite(code: code, message: handle.map { String(cString: sqlite3_errmsg($0)) } ?? "the database is closed")
        }

        /// The path of `file` as the system spells it, which sqlite takes: `URL.path` on Windows
        /// starts with a slash before the drive.
        private static func path(_ file: URL) -> String {
            file.withUnsafeFileSystemRepresentation { $0.map { String(cString: $0) } } ?? file.path
        }

        /// Tells sqlite to copy a bound text at once.
        private static var transient: sqlite3_destructor_type { unsafeBitCast(-1, to: sqlite3_destructor_type.self) }
    }

    extension Database {
        /// Opens `file` through the system's sqlite; see `open(_:schema:with:)`.
        public static func open(_ file: URL, schema: Schema) throws -> SqlDatabase {
            try open(file, schema: schema) { url in try SqliteDatabase(url) }
        }
    }
#endif
