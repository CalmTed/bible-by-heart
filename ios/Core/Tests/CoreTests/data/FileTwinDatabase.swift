import Core
import Foundation

/// A twin of sqlite for the migration runner's tests on Windows: its file holds the version and
/// every statement run, as JSON, written at once outside a transaction and at the end of one.
/// A statement naming `no_such_table` fails, as sqlite's would. Its rows are never read.
final class FileTwinDatabase: SqlDatabase {
    struct State: Equatable {
        var version = 0
        var statements: [String] = []
    }

    let file: URL
    private(set) var state: State
    private(set) var closed = false
    private var before: State?
    private var depth = 0
    private var failed = false

    init(_ file: URL) throws {
        self.file = file
        state = try Self.read(file) ?? State()
        try write()
    }

    /// What the file at `file` holds; nil when there is none.
    static func read(_ file: URL) throws -> State? {
        guard FileManager.default.fileExists(atPath: file.path) else { return nil }
        let text = try String(contentsOf: file, encoding: .utf8)
        let value = try Json.decode(text)
        guard case .integer(let version) = value["version"], case .array(let items) = value["statements"] else {
            throw FixtureError("not a twin file: \(text)")
        }
        let statements = items.compactMap { item -> String? in
            if case .string(let statement) = item { return statement }
            return nil
        }
        return State(version: Int(version), statements: statements)
    }

    func version() throws(DatabaseError) -> Int { state.version }

    func setVersion(_ version: Int) throws(DatabaseError) {
        state.version = version
        try writeOutsideTransaction()
    }

    func execute(_ sql: String, _ arguments: [SqlValue]) throws(DatabaseError) {
        if sql.contains("no_such_table") { throw .sqlite(code: 1, message: "no such table: no_such_table") }
        state.statements.append(sql)
        try writeOutsideTransaction()
    }

    func query(_ sql: String, _ arguments: [SqlValue]) throws(DatabaseError) -> [SqlRow] { [] }

    func inTransaction<T>(_ work: () throws -> T) throws -> T {
        if depth == 0 {
            before = state
            failed = false
        }
        depth += 1
        defer {
            depth -= 1
            if depth == 0 {
                if failed, let before { state = before }
                before = nil
                // A defer cannot throw; a failed write shows as a stale file in the test reading it.
                try? write()
            }
        }
        do {
            return try work()
        } catch {
            failed = true
            throw error
        }
    }

    func writeCopy(to target: URL) throws(DatabaseError) {
        do {
            try Self.text(state).write(to: target, atomically: false, encoding: .utf8)
        } catch {
            throw .file("the copy could not be written")
        }
    }

    func close() { closed = true }

    private func writeOutsideTransaction() throws(DatabaseError) {
        if depth == 0 { try write() }
    }

    private func write() throws(DatabaseError) {
        do {
            try Self.text(state).write(to: file, atomically: false, encoding: .utf8)
        } catch {
            throw .file("the twin file could not be written")
        }
    }

    private static func text(_ state: State) -> String {
        let value = JsonValue.object(
            JsonObject([
                ("version", .integer(Int64(state.version))),
                ("statements", .array(state.statements.map(JsonValue.string))),
            ]))
        do {
            return try Json.encode(value)
        } catch {
            preconditionFailure("whole numbers and text always encode: \(error)")
        }
    }
}

/// A new empty folder for one test's files.
func newFolder(_ name: String) throws -> URL {
    let folder = FileManager.default.temporaryDirectory
        .appendingPathComponent("bbh-tests")
        .appendingPathComponent("\(name)-\(UUID().uuidString)")
    try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
    return folder
}
