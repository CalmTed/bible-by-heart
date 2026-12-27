/// Where each passage's tests count: a passage a sync joined into its twin counts them in the
/// passage it became (`SyncTwins.home`), so stats, levels, repeats and reminders find them there.
/// `into` holds each joined passage's id and the id it was joined into.
public struct PassageHomes: Sendable {
    private let into: [String: String]

    public init(_ into: [String: String]) { self.into = into }

    /// The passage `passageId`'s tests count in.
    public func of(_ passageId: String) -> String {
        into.isEmpty ? passageId : SyncTwins.home(passageId) { into[$0] }
    }

    /// `passageIds` with every passage whose tests count in one of them, each once.
    public func members(_ passageIds: [String]) -> [String] {
        let wanted = Set(passageIds)
        var seen = Set<String>()
        let joined = into.keys.sorted().filter { wanted.contains(of($0)) }
        return (passageIds + joined).filter { seen.insert($0).inserted }
    }

    /// The passages whose tests count in another, by the passage they count in, that one first.
    public func groups() -> [String: [String]] {
        let grouped = Dictionary(grouping: into.keys.sorted(), by: of)
        return Dictionary(uniqueKeysWithValues: grouped.map { home, joined in (home, [home] + joined.filter { $0 != home }) })
    }

    /// The joins kept in `db`'s passages.
    static func read(_ db: SqlDatabase) throws -> PassageHomes {
        var into: [String: String] = [:]
        for row in try db.query("SELECT id, joined_into FROM passages WHERE joined_into IS NOT NULL") {
            into[try row.string("id")] = try row.string("joined_into")
        }
        return PassageHomes(into)
    }
}
