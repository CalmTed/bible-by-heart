/// Our JSON reader and writer (RFC 8259).
///
/// Reading is strict: anything that is not JSON is refused with a `JsonException` naming the
/// place, never guessed at. That includes an object naming the same key twice, since two readers
/// could each keep a different one, and nesting deeper than `maxDepth`, which stops hostile input
/// from exhausting the stack. Places count UTF-16 code units, as on Android.
///
/// Writing is compact (no spaces) and keeps every character outside the escapes as it is.
public enum Json {
    public static let maxDepth = 256

    public static func decode(_ text: String) throws(JsonException) -> JsonValue {
        var reader = Reader(Array(text.utf16))
        return try reader.readDocument()
    }

    /// The value as text; a NaN or infinite decimal, which JSON cannot hold, is refused.
    public static func encode(_ value: JsonValue) throws(JsonException) -> String {
        var out: [UInt16] = []
        try write(value, &out)
        return String(decoding: out, as: UTF16.self)
    }

    private static func write(_ value: JsonValue, _ out: inout [UInt16]) throws(JsonException) {
        switch value {
        case .null: out.append(contentsOf: "null".utf16)
        case .boolean(let flag): out.append(contentsOf: (flag ? "true" : "false").utf16)
        case .integer(let number): out.append(contentsOf: String(number).utf16)
        case .decimal(let number):
            guard number.isFinite else { throw JsonException("JSON has no \(number)", at: out.count) }
            out.append(contentsOf: "\(number)".utf16)
        case .string(let text): writeString(text, &out)
        case .array(let items):
            out.append(unit("["))
            for (index, item) in items.enumerated() {
                if index > 0 { out.append(unit(",")) }
                try write(item, &out)
            }
            out.append(unit("]"))
        case .object(let object):
            out.append(unit("{"))
            for (index, member) in object.members.enumerated() {
                if index > 0 { out.append(unit(",")) }
                writeString(member.key, &out)
                out.append(unit(":"))
                try write(member.value, &out)
            }
            out.append(unit("}"))
        }
    }

    private static func writeString(_ text: String, _ out: inout [UInt16]) {
        out.append(unit("\""))
        for code in text.utf16 {
            switch code {
            case unit("\""): out.append(contentsOf: "\\\"".utf16)
            case unit("\\"): out.append(contentsOf: "\\\\".utf16)
            case 0x0A: out.append(contentsOf: "\\n".utf16)
            case 0x0D: out.append(contentsOf: "\\r".utf16)
            case 0x09: out.append(contentsOf: "\\t".utf16)
            case 0x08: out.append(contentsOf: "\\b".utf16)
            case 0x0C: out.append(contentsOf: "\\f".utf16)
            case ..<0x20:
                let hex = String(code, radix: 16)
                out.append(contentsOf: ("\\u" + String(repeating: "0", count: 4 - hex.count) + hex).utf16)
            default: out.append(code)
            }
        }
        out.append(unit("\""))
    }

    private struct Reader {
        private let text: [UInt16]
        private var position = 0
        private var depth = 0

        init(_ text: [UInt16]) { self.text = text }

        mutating func readDocument() throws(JsonException) -> JsonValue {
            let value = try readValue()
            skipWhitespace()
            if position < text.count { throw fail("text after the value") }
            return value
        }

        private mutating func readValue() throws(JsonException) -> JsonValue {
            skipWhitespace()
            guard position < text.count else { throw fail("a value is missing") }
            let char = text[position]
            switch char {
            case unit("{"):
                try enter()
                defer { depth -= 1 }
                return .object(try readObject())
            case unit("["):
                try enter()
                defer { depth -= 1 }
                return .array(try readArray())
            case unit("\""): return .string(try readString())
            case unit("t"): return try readWord("true", .boolean(true))
            case unit("f"): return try readWord("false", .boolean(false))
            case unit("n"): return try readWord("null", .null)
            default:
                if char == unit("-") || isDigit(char) { return try readNumber() }
                throw fail("unexpected '\(describe(char))'")
            }
        }

        private mutating func enter() throws(JsonException) {
            depth += 1
            if depth > Json.maxDepth { throw fail("nested deeper than \(Json.maxDepth)") }
        }

        private mutating func readObject() throws(JsonException) -> JsonObject {
            position += 1
            var members = JsonObject()
            skipWhitespace()
            if peek() == unit("}") {
                position += 1
                return members
            }
            while true {
                skipWhitespace()
                if peek() != unit("\"") { throw fail("a key is missing") }
                let keyAt = position
                let key = try readString()
                skipWhitespace()
                try expect(unit(":"))
                let value = try readValue()
                if members[key] != nil { throw fail("the key \"\(key)\" appears twice", at: keyAt) }
                members[key] = value
                skipWhitespace()
                switch peek() {
                case unit(","): position += 1
                case unit("}"):
                    position += 1
                    return members
                default: throw fail("',' or '}' is missing")
                }
            }
        }

        private mutating func readArray() throws(JsonException) -> [JsonValue] {
            position += 1
            var items: [JsonValue] = []
            skipWhitespace()
            if peek() == unit("]") {
                position += 1
                return items
            }
            while true {
                items.append(try readValue())
                skipWhitespace()
                switch peek() {
                case unit(","): position += 1
                case unit("]"):
                    position += 1
                    return items
                default: throw fail("',' or ']' is missing")
                }
            }
        }

        private mutating func readString() throws(JsonException) -> String {
            position += 1
            var out: [UInt16] = []
            while true {
                guard position < text.count else { throw fail("the string is not closed") }
                let char = text[position]
                position += 1
                if char == unit("\"") { return String(decoding: out, as: UTF16.self) }
                if char == unit("\\") {
                    try readEscape(&out)
                } else if char < 0x20 {
                    throw fail("a control character in a string", at: position - 1)
                } else {
                    out.append(char)
                }
            }
        }

        private mutating func readEscape(_ out: inout [UInt16]) throws(JsonException) {
            guard position < text.count else { throw fail("the string is not closed") }
            let char = text[position]
            position += 1
            switch char {
            case unit("\""), unit("\\"), unit("/"): out.append(char)
            case unit("b"): out.append(0x08)
            case unit("f"): out.append(0x0C)
            case unit("n"): out.append(0x0A)
            case unit("r"): out.append(0x0D)
            case unit("t"): out.append(0x09)
            case unit("u"): out.append(try readHexCode())
            default: throw fail("unknown escape '\\\(describe(char))'", at: position - 1)
            }
        }

        private mutating func readHexCode() throws(JsonException) -> UInt16 {
            guard position + 4 <= text.count else { throw fail("\\u needs four hex digits") }
            var code: UInt16 = 0
            for _ in 0..<4 {
                guard let digit = hexDigit(text[position]) else { throw fail("\\u needs four hex digits") }
                code = code * 16 + digit
                position += 1
            }
            return code
        }

        private mutating func readNumber() throws(JsonException) -> JsonValue {
            let start = position
            if peek() == unit("-") { position += 1 }
            if peek() == unit("0") {
                position += 1
            } else if isDigit(peek()) && peek() != unit("0") {
                skipDigits()
            } else {
                throw fail("a digit is missing")
            }
            var whole = true
            if peek() == unit(".") {
                whole = false
                position += 1
                if !isDigit(peek()) { throw fail("a digit is missing") }
                skipDigits()
            }
            if peek() == unit("e") || peek() == unit("E") {
                whole = false
                position += 1
                if peek() == unit("+") || peek() == unit("-") { position += 1 }
                if !isDigit(peek()) { throw fail("a digit is missing") }
                skipDigits()
            }
            let literal = String(decoding: text[start..<position], as: UTF16.self)
            if whole, let number = Int64(literal) { return .integer(number) }
            guard let number = Double(literal), number.isFinite else {
                throw fail("the number is too large", at: start)
            }
            return .decimal(number)
        }

        private mutating func skipDigits() {
            while isDigit(peek()) { position += 1 }
        }

        private mutating func readWord(_ word: String, _ value: JsonValue) throws(JsonException) -> JsonValue {
            let units = Array(word.utf16)
            guard position + units.count <= text.count,
                  Array(text[position..<(position + units.count)]) == units
            else { throw fail("unexpected '\(describe(text[position]))'") }
            position += units.count
            return value
        }

        private mutating func expect(_ char: UInt16) throws(JsonException) {
            if peek() != char { throw fail("'\(describe(char))' is missing") }
            position += 1
        }

        private mutating func skipWhitespace() {
            while position < text.count {
                switch text[position] {
                case 0x20, 0x09, 0x0A, 0x0D: position += 1
                default: return
                }
            }
        }

        /// The code unit at the reading position, or a NUL past the end, which no rule accepts.
        private func peek() -> UInt16 { position < text.count ? text[position] : 0 }

        private func fail(_ reason: String, at: Int? = nil) -> JsonException {
            JsonException(reason, at: at ?? position)
        }
    }
}

private func isDigit(_ char: UInt16) -> Bool { char >= unit("0") && char <= unit("9") }

private func hexDigit(_ char: UInt16) -> UInt16? {
    switch char {
    case unit("0")...unit("9"): return char - unit("0")
    case unit("a")...unit("f"): return char - unit("a") + 10
    case unit("A")...unit("F"): return char - unit("A") + 10
    default: return nil
    }
}

private func describe(_ char: UInt16) -> String { String(decoding: [char], as: UTF16.self) }

/// The UTF-16 code unit of an ASCII character.
private func unit(_ char: Unicode.Scalar) -> UInt16 { UInt16(char.value) }

/// Text that is not valid JSON; `position` is the place in the text where reading stopped.
public struct JsonException: Error, Equatable, CustomStringConvertible {
    public let reason: String
    public let position: Int

    public init(_ reason: String, at position: Int) {
        self.reason = reason
        self.position = position
    }

    public var description: String { "\(reason) at \(position)" }
}
