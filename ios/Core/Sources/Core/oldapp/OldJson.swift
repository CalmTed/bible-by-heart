// Reading the old JSON, each kind checked; `at` names the place for the report. A member that
// is missing and one that is `null` are the same to the old app, so they are the same here.

extension JsonValue {
    func object(at: String) throws(OldStateException) -> JsonObject {
        guard case .object(let object) = self else { throw OldStateException("\(at): not an object") }
        return object
    }

    func list(at: String) throws(OldStateException) -> [JsonValue] {
        guard case .array(let items) = self else { throw OldStateException("\(at): not a list") }
        return items
    }

    func long(at: String) throws(OldStateException) -> Int64 {
        guard case .integer(let number) = self else { throw OldStateException("\(at): not a whole number: \(oldText)") }
        return number
    }

    func text(at: String) throws(OldStateException) -> String {
        guard case .string(let text) = self else { throw OldStateException("\(at): not a text: \(oldText)") }
        return text
    }

    /// The value as JSON text, for a report.
    var oldText: String { (try? Json.encode(self)) ?? "?" }
}

extension JsonObject {
    func present(_ key: String) -> JsonValue? {
        guard let value = self[key], value != .null else { return nil }
        return value
    }

    func need(_ key: String, at: String) throws(OldStateException) -> JsonValue {
        guard let value = present(key) else { throw OldStateException("\(at): no \(key)") }
        return value
    }

    func object(_ key: String, at: String) throws(OldStateException) -> JsonObject {
        try need(key, at: at).object(at: "\(at).\(key)")
    }

    func objectOrNil(_ key: String, at: String) throws(OldStateException) -> JsonObject? {
        guard let value = present(key) else { return nil }
        return try value.object(at: "\(at).\(key)")
    }

    func list(_ key: String, at: String) throws(OldStateException) -> [JsonValue] {
        try need(key, at: at).list(at: "\(at).\(key)")
    }

    func listOrNil(_ key: String, at: String) throws(OldStateException) -> [JsonValue]? {
        guard let value = present(key) else { return nil }
        return try value.list(at: "\(at).\(key)")
    }

    func long(_ key: String, at: String) throws(OldStateException) -> Int64 {
        try need(key, at: at).long(at: "\(at).\(key)")
    }

    func longOrNil(_ key: String, at: String) throws(OldStateException) -> Int64? {
        guard let value = present(key) else { return nil }
        return try value.long(at: "\(at).\(key)")
    }

    func text(_ key: String, at: String) throws(OldStateException) -> String {
        try need(key, at: at).text(at: "\(at).\(key)")
    }

    func textOrNil(_ key: String, at: String) throws(OldStateException) -> String? {
        guard let value = present(key) else { return nil }
        return try value.text(at: "\(at).\(key)")
    }

    func booleanOrNil(_ key: String, at: String) throws(OldStateException) -> Bool? {
        guard let value = present(key) else { return nil }
        guard case .boolean(let flag) = value else { throw OldStateException("\(at).\(key): not true or false: \(value.oldText)") }
        return flag
    }

    /// A copy with `changes` applied in place; a `nil` value removes the member.
    func with(_ changes: (String, JsonValue?)...) -> JsonObject {
        var copy = self
        for (key, value) in changes { copy[key] = value }
        return copy
    }

    /// The member, or `null` when it is missing.
    func orNull(_ key: String) -> JsonValue { self[key] ?? .null }
}
