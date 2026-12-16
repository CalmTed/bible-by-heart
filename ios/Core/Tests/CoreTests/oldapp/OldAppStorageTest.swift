import Foundation
import XCTest

@testable import Core

/// Reading the old app's key-value folder as it leaves it on the iPhone.
final class OldAppStorageTest: XCTestCase {
    typealias OldState = OldAppStorage.OldState

    private func envelope(_ state: String) -> String { "{\"rawData\":\(state)}" }

    private func state(_ text: String) throws -> JsonObject {
        guard case .object(let object) = try Json.decode(text) else { throw FixtureError("not an object") }
        return object
    }

    func testNoFolderMeansTheOldAppLeftNothing() throws {
        XCTAssertEqual(.absent, OldAppStorage.read([try newFolder("old-none").appendingPathComponent("missing")]))
    }

    func testAManifestWithoutTheValuesMeansTheOldAppLeftNothing() throws {
        let folder = try writeOldFolder("old-no-values", values: ["settings": "{}"])
        XCTAssertEqual(.absent, OldAppStorage.read([folder]))
    }

    func testTheStateIsTheRawDataOfTheDataValue() throws {
        let sample = #"{"version": "0.1.1", "note": "short"}"#
        let folder = try writeOldFolder("old-inline", values: ["data": envelope(sample)])
        XCTAssertEqual(.found(state: try state(sample), row: "data", skipped: nil), OldAppStorage.read([folder]))
    }

    func testALongValueIsReadFromItsOwnFile() throws {
        let sample = "{\"version\": \"0.1.1\", \"note\": \"\(String(repeating: "Слово ", count: 1000))\"}"
        let folder = try writeOldFolder("old-in-file", values: ["data": envelope(sample)])
        XCTAssertTrue(FileManager.default.fileExists(atPath: folder.appendingPathComponent("8d777f385d3dfec8815d20f7496026dc").path))
        XCTAssertEqual(.found(state: try state(sample), row: "data", skipped: nil), OldAppStorage.read([folder]))
    }

    func testTheBackupValueIsReadWhenTheDataValueCannotBe() throws {
        let sample = #"{"version": "0.1.1"}"#
        let broken = try writeOldFolder("old-broken-data", values: ["data": #"{"rawData":"#, "backup": envelope(sample)])
        guard case .found(let found, let row, let skipped) = OldAppStorage.read([broken]) else { return XCTFail("nothing found") }
        XCTAssertEqual(try state(sample), found)
        XCTAssertEqual("backup", row)
        XCTAssertTrue(skipped?.hasPrefix("data: JsonException") == true, skipped ?? "nil")

        let notState = try writeOldFolder("old-not-state", values: ["data": #"{"rawData": 5}"#, "backup": envelope(sample)])
        XCTAssertEqual("backup", rowOf(OldAppStorage.read([notState])))
        let missing = try writeOldFolder("old-no-data", values: ["backup": envelope(sample)])
        XCTAssertEqual("backup", rowOf(OldAppStorage.read([missing])))
    }

    func testAValueWhoseFileIsGoneCountsAsNone() throws {
        let sample = #"{"version": "0.1.1"}"#
        let folder = try writeOldFolder("old-file-gone", values: ["backup": envelope(sample)])
        try writeManifest(folder, #"{"data": null, "backup": \#(quoted(envelope(sample)))}"#)
        XCTAssertEqual(.found(state: try state(sample), row: "backup", skipped: nil), OldAppStorage.read([folder]))
    }

    func testValuesThatCannotBeReadAreReportedNotMistakenForNoData() throws {
        let folder = try writeOldFolder("old-unreadable", values: ["data": "not json", "backup": "[]"])
        guard case .unreadable(let reason) = OldAppStorage.read([folder]) else { return XCTFail("not reported") }
        XCTAssertTrue(reason.contains("data:") && reason.contains("backup:"), reason)
    }

    func testADamagedManifestIsReportedAndKept() throws {
        let folder = try writeOldFolder("old-damaged", values: [:])
        try writeManifest(folder, "{\"data\": ")
        guard case .unreadable(let reason) = OldAppStorage.read([folder]) else { return XCTFail("not reported") }
        XCTAssertTrue(reason.hasPrefix("manifest: "), reason)
        XCTAssertEqual("{\"data\": ", try String(contentsOf: folder.appendingPathComponent("manifest.json"), encoding: .utf8))
    }

    func testTheFirstFolderWithAManifestIsRead() throws {
        let later = try writeOldFolder("old-later", values: ["data": envelope(#"{"version": "0.1.1", "where": "later"}"#)])
        let earlier = try writeOldFolder("old-earlier", values: ["data": envelope(#"{"version": "0.1.1", "where": "earlier"}"#)])
        let none = try newFolder("old-first-none")
        guard case .found(let found, _, _) = OldAppStorage.read([none, later, earlier]) else { return XCTFail("nothing found") }
        XCTAssertEqual(.string("later"), found["where"])
    }

    func testTheFoldersAreApplicationSupportUnderTheBundleIdThenDocuments() {
        let folders = OldAppStorage.folders(
            applicationSupport: URL(fileURLWithPath: "/a/Application Support"),
            documents: URL(fileURLWithPath: "/a/Documents"),
            bundleId: "com.CalmTed.bibleByHeart"
        )
        XCTAssertEqual(
            ["/a/Application Support/com.CalmTed.bibleByHeart/RCTAsyncLocalStorage_V1", "/a/Documents/RCTAsyncLocalStorage_V1"],
            folders.map(\.path)
        )
    }

    func testReadingChangesNoFile() throws {
        let long = String(repeating: "x", count: 2000)
        let folder = try writeOldFolder("old-unchanged", values: ["data": envelope("{\"version\": \"0.1.1\", \"n\": \"\(long)\"}")])
        let before = try contents(folder)
        _ = OldAppStorage.read([folder])
        XCTAssertEqual(before, try contents(folder))
    }

    private func rowOf(_ state: OldState) -> String? {
        if case .found(_, let row, _) = state { return row }
        return nil
    }

    private func contents(_ folder: URL) throws -> [String: Data] {
        var files: [String: Data] = [:]
        for name in try FileManager.default.contentsOfDirectory(atPath: folder.path) {
            files[name] = try Data(contentsOf: folder.appendingPathComponent(name))
        }
        return files
    }
}

/// The old app's folder as it leaves it, in a new folder named `name`: each of `values` in the
/// manifest, or in a file of its own when longer than 1024 characters, as the old storage keeps it.
func writeOldFolder(_ name: String, values: [String: String]) throws -> URL {
    let folder = try newFolder(name).appendingPathComponent(OldAppStorage.folderName)
    try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
    var manifest = JsonObject()
    for (key, value) in values.sorted(by: { $0.key < $1.key }) {
        if value.utf16.count <= 1024 {
            manifest[key] = .string(value)
        } else {
            guard let file = OldAppStorage.valueFiles[key] else { throw FixtureError("no file name for \(key)") }
            try Data(value.utf8).write(to: folder.appendingPathComponent(file))
            manifest[key] = .null
        }
    }
    try writeManifest(folder, try Json.encode(.object(manifest)))
    return folder
}

func writeManifest(_ folder: URL, _ text: String) throws {
    try Data(text.utf8).write(to: folder.appendingPathComponent(OldAppStorage.manifestName))
}

/// `text` as a JSON string.
func quoted(_ text: String) -> String { (try? Json.encode(.string(text))) ?? "" }
