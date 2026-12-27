import Core
import Foundation
import XCTest

/// The shared rule cases in `fixtures/` at the repo root, written by the Android tests.
enum Fixtures {
    /// `fixtures/`, found from this file's place: ios/Core/Tests/CoreTests/ in the repo.
    static let folder: URL = URL(fileURLWithPath: #filePath)
        .deletingLastPathComponent()
        .deletingLastPathComponent()
        .deletingLastPathComponent()
        .deletingLastPathComponent()
        .deletingLastPathComponent()
        .appendingPathComponent("fixtures")

    /// The cases of `<name>.json`; a missing or broken file fails the test that asked.
    static func cases(_ name: String) throws -> [JsonValue] {
        let url = folder.appendingPathComponent("\(name).json")
        let text = try String(contentsOf: url, encoding: .utf8)
        guard case .array(let cases) = try Json.decode(text), !cases.isEmpty else {
            throw FixtureError("\(name).json holds no cases")
        }
        return cases
    }
}

struct FixtureError: Error, CustomStringConvertible {
    let description: String

    init(_ description: String) { self.description = description }
}

extension JsonValue {
    func int64(_ key: String) throws -> Int64 {
        guard case .integer(let value) = self[key] else { throw FixtureError("\(key) is not a whole number") }
        return value
    }

    func int(_ key: String) throws -> Int { Int(try int64(key)) }

    func string(_ key: String) throws -> String {
        guard case .string(let value) = self[key] else { throw FixtureError("\(key) is not a string") }
        return value
    }

    /// A string, or nil where the case holds null.
    func optionalString(_ key: String) throws -> String? {
        if case .null = self[key] { return nil }
        return try string(key)
    }

    func strings(_ key: String) throws -> [String] {
        try array(key).map { item in
            guard case .string(let value) = item else { throw FixtureError("\(key) holds \(item), not a string") }
            return value
        }
    }

    func ints(_ key: String) throws -> [Int] { try array(key).map { Int(try $0.integer()) } }

    /// Whole numbers, or nil where the case holds null.
    func optionalInts(_ key: String) throws -> [Int]? {
        if case .null = self[key] { return nil }
        return try ints(key)
    }

    func bool(_ key: String) throws -> Bool {
        guard let value = self[key] else { throw FixtureError("no \(key)") }
        return try value.boolean()
    }

    func array(_ key: String) throws -> [JsonValue] {
        guard case .array(let value) = self[key] else { throw FixtureError("\(key) is not an array") }
        return value
    }

    /// A number, whole or not, as a double.
    func number() throws -> Double {
        switch self {
        case .integer(let value): return Double(value)
        case .decimal(let value): return value
        default: throw FixtureError("\(self) is not a number")
        }
    }

    func boolean() throws -> Bool {
        guard case .boolean(let value) = self else { throw FixtureError("\(self) is not a boolean") }
        return value
    }

    func integer() throws -> Int64 {
        guard case .integer(let value) = self else { throw FixtureError("\(self) is not a whole number") }
        return value
    }
}
