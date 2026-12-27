import Foundation

/// Reads the state the React Native app left on the iPhone: its key-value folder
/// `RCTAsyncLocalStorage_V1`, where `manifest.json` maps each key to its value, or to `null`
/// when the value was too long to keep there and sits in a file of its own named by the MD5 of
/// the key. Each value is JSON text of `{"rawData": <value>}`. The `data` value holds the state;
/// the `backup` value, the state as it was up to a day earlier, is read only when `data` is
/// missing or cannot be read.
///
/// The files are only read, never changed or deleted, so the old data stays as a fallback
/// whatever happens here. Disk work: call it on the task executor, never on the main thread.
public enum OldAppStorage {
    /// What the phone holds of the old app.
    public enum OldState: Equatable, Sendable {
        /// The old app never stored a state here: nothing to bring over.
        case absent
        /// The state, taken from the value named `row`; `skipped` says why the values before it
        /// could not be read, or is nil.
        case found(state: JsonObject, row: String, skipped: String?)
        /// The old app stored something, but no value could be read as a state; `reason` says
        /// why, for a report.
        case unreadable(reason: String)
    }

    /// The folder's name.
    static let folderName = "RCTAsyncLocalStorage_V1"
    static let manifestName = "manifest.json"
    static let dataRow = "data"

    /// The value of the rolling daily copy: the state as it was up to a day earlier.
    public static let backupRow = "backup"

    /// The file a long value of each key is kept in: the MD5 of the key in lowercase hex.
    static let valueFiles = [
        dataRow: "8d777f385d3dfec8815d20f7496026dc",
        backupRow: "402051f4be0cc3aad33bcf3ac3d6532b",
    ]

    /// Where the old app kept the folder, where it was last first: in Application Support under
    /// the bundle id, then in Documents, where its earlier versions kept it until a start moved it.
    public static func folders(applicationSupport: URL, documents: URL, bundleId: String) -> [URL] {
        [
            applicationSupport.appendingPathComponent(bundleId).appendingPathComponent(folderName),
            documents.appendingPathComponent(folderName),
        ]
    }

    /// The state in the first of `folders` that holds a manifest.
    public static func read(_ folders: [URL]) -> OldState {
        let files = FileManager.default
        guard let folder = folders.first(where: { files.fileExists(atPath: $0.appendingPathComponent(manifestName).path) }) else {
            return .absent
        }
        let manifest: JsonObject
        do {
            manifest = try manifestOf(folder)
        } catch {
            return .unreadable(reason: "manifest: \(describe(error))")
        }
        var reasons: [String] = []
        for row in [dataRow, backupRow] {
            do {
                guard let text = try value(row, manifest: manifest, folder: folder) else { continue }
                return .found(state: try stateOf(text), row: row, skipped: reasons.isEmpty ? nil : reasons.joined(separator: "; "))
            } catch {
                reasons.append("\(row): \(describe(error))")
            }
        }
        return reasons.isEmpty ? .absent : .unreadable(reason: reasons.joined(separator: "; "))
    }

    /// The error's kind and what it says, for a report.
    static func describe(_ error: any Error) -> String {
        let kind = String(describing: type(of: error))
        let text = "\(error)"
        return text.isEmpty || text == kind ? kind : "\(kind): \(text)"
    }

    private static func manifestOf(_ folder: URL) throws -> JsonObject {
        let text = try readText(folder.appendingPathComponent(manifestName))
        guard case .object(let manifest) = try Json.decode(text) else { throw OldStateException("the manifest is not an object") }
        return manifest
    }

    /// The value of `key`, or nil when there is none: no member, or a member whose file is gone,
    /// which the old app read as none too.
    private static func value(_ key: String, manifest: JsonObject, folder: URL) throws -> String? {
        switch manifest[key] {
        case nil: return nil
        case .string(let text): return text
        case .null:
            guard let name = valueFiles[key] else { return nil }
            let file = folder.appendingPathComponent(name)
            guard FileManager.default.fileExists(atPath: file.path) else { return nil }
            return try readText(file)
        case let other?: throw OldStateException("the manifest holds no text for it: \(other.oldText)")
        }
    }

    private static func readText(_ file: URL) throws -> String {
        let data = try Data(contentsOf: file)
        guard let text = String(data: data, encoding: .utf8) else { throw OldStateException("\(file.lastPathComponent) is not UTF-8 text") }
        return text
    }

    private static func stateOf(_ text: String) throws -> JsonObject {
        guard case .object(let envelope) = try Json.decode(text) else { throw OldStateException("the value is not an object") }
        guard case .object(let state) = envelope["rawData"] else { throw OldStateException("no state object in the value") }
        return state
    }
}
