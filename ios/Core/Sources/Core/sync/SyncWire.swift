/// The sync call's JSON both ways, as the bbh-shared contract package describes it.
public enum SyncWire {
    public static func ask(_ ask: SyncAsk) -> JsonObject {
        var members: [(String, JsonValue)] = [("log", .string(ask.log.rawValue)), ("after", .integer(ask.after))]
        if let sum = ask.sum { members.append(("sum", .string(sum))) }
        members.append(("changes", .array(ask.changes.map { .object(change($0)) })))
        return JsonObject(members)
    }

    /// The answer in `body`; `ApiFormatException` for any other shape, and for a change of another log than `log`.
    public static func answer(_ body: String, log: SyncLog) throws -> SyncAnswer {
        guard case .object(let json) = try Json.decode(body) else { throw ApiFormatException("the sync answer is not an object") }
        let result = try text(json, "result")
        switch result {
        case "taken":
            return .taken(upTo: try number(json, "upTo"))
        case "newer":
            guard case .array(let changes) = json["changes"] else { throw ApiFormatException("changes is not a list") }
            var sum: String?
            if let value = json["sum"] {
                guard case .string(let text) = value else { throw ApiFormatException("sum is not a string") }
                sum = text
            }
            return .newer(
                SyncNewer(
                    upTo: try number(json, "upTo"),
                    left: try number(json, "left"),
                    changes: try changes.map { try numbered($0, log) },
                    sum: sum
                ))
        case "start-over":
            return .startOver
        default:
            throw ApiFormatException("unknown sync result \(result)")
        }
    }

    private static func change(_ change: SyncChange) -> JsonObject {
        JsonObject([
            ("part", .string(change.record.part.rawValue)),
            ("mark", .string(change.mark)),
            ("record", .object(change.record.json)),
        ])
    }

    private static func numbered(_ value: JsonValue, _ log: SyncLog) throws -> SyncNumbered {
        guard case .object(let json) = value else { throw ApiFormatException("a change is not an object") }
        let code = try text(json, "part")
        guard let part = log.parts.first(where: { $0.rawValue == code }) else {
            throw ApiFormatException("part \(code) is not of the \(log.rawValue) log")
        }
        guard case .object(let record) = json["record"] else { throw ApiFormatException("a record is not an object") }
        let read: SyncRecord
        do {
            read = try SyncRecord(part: part, json: record)
        } catch {
            throw ApiFormatException("a record has no id")
        }
        return SyncNumbered(number: try number(json, "number"), change: SyncChange(mark: try text(json, "mark"), record: read))
    }

    private static func text(_ json: JsonObject, _ member: String) throws -> String {
        guard case .string(let value) = json[member] else { throw ApiFormatException("\(member) is not a string") }
        return value
    }

    private static func number(_ json: JsonObject, _ member: String) throws -> Int64 {
        guard case .integer(let number) = json[member] else { throw ApiFormatException("\(member) is not a whole number") }
        guard number >= 0 else { throw ApiFormatException("\(member) is negative") }
        return number
    }
}
