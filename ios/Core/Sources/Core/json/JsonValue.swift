/// A JSON value. `Json` turns text into these and these into text.
///
/// Whole numbers and fractions are separate kinds so a whole number (an epoch millisecond, an
/// index) comes back exactly as it was written; a double cannot hold every `Int64`.
public enum JsonValue: Equatable, Sendable {
    case null
    case boolean(Bool)
    /// A number written without a fraction or an exponent that fits in an `Int64`.
    case integer(Int64)
    /// Any other number. JSON has no NaN or infinity; `Json` refuses to read or write them.
    case decimal(Double)
    case string(String)
    case array([JsonValue])
    /// An object; its members keep the order they were written or put in.
    case object(JsonObject)

    /// The member named `key` when this is an object.
    public subscript(key: String) -> JsonValue? {
        if case .object(let object) = self { return object[key] }
        return nil
    }
}

/// An object's members in their order; a key appears once.
public struct JsonObject: Equatable, Sendable {
    public private(set) var keys: [String] = []
    private var values: [String: JsonValue] = [:]

    public init() {}

    /// The members in the given order; a later member with a key already seen replaces it in place.
    public init(_ members: [(String, JsonValue)]) {
        for (key, value) in members { self[key] = value }
    }

    public var members: [(key: String, value: JsonValue)] {
        keys.compactMap { key in values[key].map { (key: key, value: $0) } }
    }

    public var isEmpty: Bool { keys.isEmpty }

    public subscript(key: String) -> JsonValue? {
        get { values[key] }
        set {
            if let newValue {
                if values.updateValue(newValue, forKey: key) == nil { keys.append(key) }
            } else if values.removeValue(forKey: key) != nil {
                keys.removeAll { $0 == key }
            }
        }
    }
}
