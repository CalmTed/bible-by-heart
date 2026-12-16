/// A stored record that cannot be read back as what the app writes. The app never writes one, so
/// it means a damaged file or a record from a newer app version; it is reported, never guessed at.
public struct StoredDataError: Error, Equatable, CustomStringConvertible {
    public let description: String

    public init(_ description: String) { self.description = description }
}

/// `value`, or a `StoredDataError` naming `what` when it is missing.
func stored<T>(_ value: T?, _ what: String) throws(StoredDataError) -> T {
    guard let value else { throw StoredDataError("unreadable \(what)") }
    return value
}

/// Lists of ids in a part's row are joined by commas: a random id never holds one, and the
/// list stays readable in the table. An empty list is the empty text.
public enum IdList {
    public static func join(_ ids: [String]) throws(InvalidValue) -> String {
        for id in ids where id.isEmpty || id.contains(",") {
            throw InvalidValue("an id in a list is not empty and has no comma: '\(id)'")
        }
        return ids.joined(separator: ",")
    }

    public static func split(_ text: String) -> [String] {
        text.isEmpty ? [] : text.split(separator: ",", omittingEmptySubsequences: false).map(String.init)
    }
}

// Reading stored JSON, each kind checked.
extension JsonValue {
    func asString() throws(StoredDataError) -> String {
        guard case .string(let value) = self else { throw StoredDataError("not a string: \(self)") }
        return value
    }

    func asBoolean() throws(StoredDataError) -> Bool {
        guard case .boolean(let value) = self else { throw StoredDataError("not a boolean: \(self)") }
        return value
    }

    func asInt64() throws(StoredDataError) -> Int64 {
        guard case .integer(let value) = self else { throw StoredDataError("not a whole number: \(self)") }
        return value
    }

    func asInt() throws(StoredDataError) -> Int {
        let value = try asInt64()
        guard value >= Int64(Int32.min), value <= Int64(Int32.max) else { throw StoredDataError("too large: \(value)") }
        return Int(value)
    }

    func asArray() throws(StoredDataError) -> [JsonValue] {
        guard case .array(let items) = self else { throw StoredDataError("not a list: \(self)") }
        return items
    }

    func asObject() throws(StoredDataError) -> JsonObject {
        guard case .object(let object) = self else { throw StoredDataError("not an object: \(self)") }
        return object
    }
}

extension JsonObject {
    func required(_ key: String) throws(StoredDataError) -> JsonValue {
        guard let value = self[key] else { throw StoredDataError("no '\(key)' in \(self)") }
        return value
    }
}

extension JsonValue {
    func asStringOrNil() throws(StoredDataError) -> String? {
        if case .null = self { return nil }
        return try asString()
    }

    /// `text` as JSON: a string, or null when absent.
    static func of(_ text: String?) -> JsonValue { text.map(JsonValue.string) ?? .null }
}
