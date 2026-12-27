/// Which record: its part and its id.
public struct SyncKey: Hashable, Sendable {
    public let part: SyncPart
    public let id: String

    public init(part: SyncPart, id: String) {
        self.part = part
        self.id = id
    }
}

/// A record as it travels in a log: its part and its JSON, with `id` and, in the records log,
/// `updatedAt` and `gone` among its members. Members this app does not know are kept as they came.
public struct SyncRecord: Sendable {
    public static let updatedAtMember = "updatedAt"
    public static let goneMember = "gone"

    public let part: SyncPart
    public let json: JsonObject
    public let id: String

    public init(part: SyncPart, json: JsonObject) throws(InvalidValue) {
        guard case .string(let id) = json["id"], !id.isEmpty else { throw InvalidValue("a \(part) record has no id") }
        self.part = part
        self.json = json
        self.id = id
    }

    public var key: SyncKey { SyncKey(part: part, id: id) }

    public var updatedAt: Int64 {
        if case .integer(let time) = json[SyncRecord.updatedAtMember] { return time }
        return 0
    }

    public var gone: Bool {
        if case .object = json[SyncRecord.goneMember] { return true }
        return false
    }

    /// The record this one was joined into, when it was.
    public var into: String? {
        if case .object(let gone) = json[SyncRecord.goneMember], case .string(let into) = gone["into"] { return into }
        return nil
    }

    /// Equal in everything but `updatedAt`: what a record holds is compared, never its time.
    public func sameContent(_ other: SyncRecord) -> Bool {
        var mine = json
        var theirs = other.json
        mine[SyncRecord.updatedAtMember] = nil
        theirs[SyncRecord.updatedAtMember] = nil
        return part == other.part && SyncRecord.same(.object(mine), .object(theirs))
    }

    /// Equal in content and time.
    public func same(_ other: SyncRecord) -> Bool {
        part == other.part && SyncRecord.same(.object(json), .object(other.json))
    }

    /// The record with `member` set to `value`, or left out when `value` is nil; an id stays a non-empty text.
    public func with(_ member: String, _ value: JsonValue?) -> SyncRecord {
        var members = json
        var newId = id
        if member == "id" {
            guard case .string(let given)? = value, !given.isEmpty else { return self }
            newId = given
        }
        members[member] = value
        return SyncRecord(part: part, json: members, id: newId)
    }

    public func withUpdatedAt(_ time: Int64) -> SyncRecord { with(SyncRecord.updatedAtMember, .integer(time)) }

    /// The ids a member holds as a list of strings; nil when it holds anything else.
    public func ids(_ member: String) -> [String]? {
        guard case .array(let items) = json[member] else { return nil }
        var ids: [String] = []
        for item in items {
            guard case .string(let id) = item else { return nil }
            ids.append(id)
        }
        return ids
    }

    /// Two JSON values equal whatever the order of their objects' members, as on Android.
    public static func same(_ a: JsonValue?, _ b: JsonValue?) -> Bool {
        switch (a, b) {
        case (nil, nil): return true
        case (.object(let x)?, .object(let y)?):
            return x.keys.count == y.keys.count && x.members.allSatisfy { same($0.value, y[$0.key]) }
        case (.array(let x)?, .array(let y)?):
            return x.count == y.count && zip(x, y).allSatisfy { same($0, $1) }
        default: return a == b
        }
    }

    /// A record whose `json` holds `id` already.
    init(part: SyncPart, json: JsonObject, id: String) {
        self.part = part
        self.json = json
        self.id = id
    }
}

/// A record as the account had it when the phone last synced, with the mark of that change.
public struct SyncCopy: Sendable {
    public let record: SyncRecord
    public let mark: String

    public init(record: SyncRecord, mark: String) {
        self.record = record
        self.mark = mark
    }
}
