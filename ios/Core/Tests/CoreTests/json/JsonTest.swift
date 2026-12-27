import Core
import XCTest

final class JsonTest: XCTestCase {
    private func refused(_ text: String, file: StaticString = #filePath, line: UInt = #line) -> JsonException? {
        do throws(JsonException) {
            let value = try Json.decode(text)
            XCTFail("'\(text)' was read as \(value)", file: file, line: line)
            return nil
        } catch {
            return error
        }
    }

    func testReadsEveryKindOfValue() throws {
        let value = try Json.decode(#" { "a": [1, -2.5, 3e2, true, false, null], "b": {"c": "d"}, "e": [], "f": {} } "#)
        let expected = JsonValue.object(
            JsonObject([
                ("a", .array([.integer(1), .decimal(-2.5), .decimal(300), .boolean(true), .boolean(false), .null])),
                ("b", .object(JsonObject([("c", .string("d"))]))),
                ("e", .array([])),
                ("f", .object(JsonObject())),
            ]))
        XCTAssertEqual(expected, value)
    }

    func testWritesCompactlyInTheGivenOrder() throws {
        let value = JsonValue.object(
            JsonObject([
                ("z", .integer(1)),
                ("a", .array([.null, .boolean(true), .decimal(0.5)])),
                ("m", .object(JsonObject())),
            ]))
        XCTAssertEqual(#"{"z":1,"a":[null,true,0.5],"m":{}}"#, try Json.encode(value))
    }

    func testKeepsTheOrderOfObjectMembers() throws {
        let text = #"{"b":1,"a":2,"c":3}"#
        let value = try Json.decode(text)
        guard case .object(let object) = value else { return XCTFail("not an object") }
        XCTAssertEqual(["b", "a", "c"], object.keys)
        XCTAssertEqual(text, try Json.encode(value))
    }

    func testWholeNumbersStayExact() throws {
        let largest = try Json.decode(String(Int64.max))
        XCTAssertEqual(.integer(Int64.max), largest)
        XCTAssertEqual(.integer(Int64.min), try Json.decode(String(Int64.min)))
        XCTAssertEqual(String(Int64.max), try Json.encode(largest))
        XCTAssertEqual("1733356800123", try Json.encode(try Json.decode("1733356800123")))
    }

    func testWholeNumbersBeyondAnInt64ReadAsDecimals() throws {
        XCTAssertEqual(.decimal(9.223372036854775808E18), try Json.decode("9223372036854775808"))
    }

    func testDecimalsRoundTrip() throws {
        for number in [0.1, -2.5, 1e-7, 6.02e23, 1.0] {
            XCTAssertEqual(.decimal(number), try Json.decode(try Json.encode(.decimal(number))))
        }
    }

    func testNoNumberJsonCannotHold() {
        XCTAssertThrowsError(try Json.encode(.decimal(.nan)))
        XCTAssertThrowsError(try Json.encode(.array([.decimal(.infinity)])))
        XCTAssertNotNil(refused("1e999"))
    }

    func testEscapesWhatJsonRequiresAndKeepsTheRest() throws {
        let text = "Він сказав: \"Ось\" \\ шлях\n\t\r\u{08}\u{0C}\u{01} — Ἰησοῦς 😀"
        let encoded = try Json.encode(.string(text))
        XCTAssertEqual(#""Він сказав: \"Ось\" \\ шлях\n\t\r\b\f\u0001 — Ἰησοῦς 😀""#, encoded)
        XCTAssertEqual(.string(text), try Json.decode(encoded))
    }

    func testReadsEveryEscape() throws {
        XCTAssertEqual(
            .string("\"\\/\u{08}\u{0C}\n\r\tЇ😀"),
            try Json.decode(#""\"\\\/\b\f\n\r\t\u0407\ud83d\ude00""#)
        )
    }

    func testARoundTripGivesBackTheSameValue() throws {
        let value = JsonValue.object(
            JsonObject([
                ("id", .string("a1b2")),
                ("tags", .array([.string("x"), .string("y")])),
                ("address", .object(JsonObject([("book", .integer(43)), ("chapter", .integer(3)), ("verse", .integer(16))]))),
                ("level", .null),
                ("nested", .array([.array([.array([])])])),
            ]))
        XCTAssertEqual(value, try Json.decode(try Json.encode(value)))
    }

    func testRefusesWhatIsNotJson() {
        let texts = [
            "", "   ", "{", "[1,]", "[1 2]", "{\"a\":1,}", "{\"a\" 1}", "{a:1}", "{'a':1}", "01", "-",
            "1.", ".5", "+1", "1e", "tru", "nul", "NaN", "\"abc", "\"\\x\"", "\"\\u12\"", "\"\\u12g4\"",
            "1 2", "[] x", "// note\n1",
        ]
        for text in texts {
            XCTAssertNotNil(refused(text), "'\(text)' is refused")
        }
    }

    func testRefusesARawControlCharacterInAString() {
        XCTAssertEqual(3, refused("\"ab\ncd\"")?.position)
    }

    func testRefusesAKeyNamedTwice() {
        XCTAssertEqual(13, refused(#"{"a":1,"b":2,"a":3}"#)?.position)
    }

    func testNamesWhereReadingStopped() {
        XCTAssertEqual(6, refused("[1, 2,]")?.position)
    }

    func testPlacesCountUtf16UnitsAsOnAndroid() {
        XCTAssertEqual(8, refused("[\"😀😀\",]")?.position)
    }

    func testRefusesNestingDeeperThanTheLimit() throws {
        let depth = Json.maxDepth
        _ = try Json.decode(String(repeating: "[", count: depth) + String(repeating: "]", count: depth))
        XCTAssertNotNil(refused(String(repeating: "[", count: depth + 1) + String(repeating: "]", count: depth + 1)))
        XCTAssertNotNil(refused(String(repeating: "{\"a\":", count: depth + 1) + "1" + String(repeating: "}", count: depth + 1)))
    }

    func testAcceptsOnlyJsonWhitespace() throws {
        XCTAssertEqual(.integer(1), try Json.decode(" \t\r\n1\n"))
        XCTAssertNotNil(refused("\u{00A0}1"))
    }
}
