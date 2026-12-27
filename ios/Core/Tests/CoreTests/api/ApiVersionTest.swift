import Core
import Foundation
import XCTest

final class ApiVersionTest: XCTestCase {
    func testTheCurrentVersionIsCompatibleWithAMatchingServer() {
        XCTAssertTrue(ApiVersion.isCompatible(ApiVersion.current))
    }

    func testAMismatchedServerVersionIsNotCompatible() {
        XCTAssertFalse(ApiVersion.isCompatible("9.9.9"))
    }

    func testAnUnknownAppVersionFallsBackToExactMatch() {
        XCTAssertTrue(ApiVersion.isCompatible("1.2.3", appVersion: "1.2.3"))
        XCTAssertFalse(ApiVersion.isCompatible("1.2.3", appVersion: "4.5.6"))
    }

    /// A file of the contract package beside this repository; skipped when it is not checked out.
    private func sharedFile(_ name: String) throws -> String {
        let url = Fixtures.folder.deletingLastPathComponent().deletingLastPathComponent()
            .appendingPathComponent("bbh-shared/src").appendingPathComponent(name)
        guard FileManager.default.fileExists(atPath: url.path) else {
            throw XCTSkip("bbh-shared is not checked out beside this repository")
        }
        return try String(contentsOf: url, encoding: .utf8)
    }

    private func matches(_ pattern: String, _ text: String) throws -> [String] {
        let regex = try NSRegularExpression(pattern: pattern)
        return regex.matches(in: text, range: NSRange(text.startIndex..., in: text)).compactMap { match in
            Range(match.range(at: 1), in: text).map { String(text[$0]) }
        }
    }

    func testTheVersionMatchesTheContractPackage() throws {
        let file = try sharedFile("apiVersion.ts")
        XCTAssertEqual([ApiVersion.current], try matches("API_VERSION\\s*=\\s*\"([^\"]+)\"", file))
    }

    func testTheEndpointsMatchTheContractPackage() throws {
        let file = try sharedFile("endpoints.ts")
        let start = try XCTUnwrap(file.range(of: "API_ENDPOINTS = {"))
        let block = file[start.upperBound...].prefix { $0 != "}" }
        let sharedPaths = try matches(":\\s*\"([^\"]+)\"", String(block))
        XCTAssertFalse(sharedPaths.isEmpty)
        XCTAssertEqual(sharedPaths, ApiEndpoint.allCases.map(\.path))
    }
}
