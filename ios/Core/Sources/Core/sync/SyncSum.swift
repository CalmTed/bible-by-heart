/// One record of a log as its sum counts it.
public struct SyncSumLine: Equatable, Sendable {
    public let part: SyncPart
    public let id: String
    public let mark: String

    public init(part: SyncPart, id: String, mark: String) {
        self.part = part
        self.id = id
        self.mark = mark
    }
}

/// The sum of a log, compared by the phone and the server before either takes the other's
/// changes: the SHA-256, in lowercase hex, of the log's lines sorted in ASCII order and joined by
/// "\n". A line of the records log is "part\tid\tmark"; one of the history is the id alone, as a
/// test is never changed. Ids and marks are plain ASCII, so every platform sorts them alike.
public enum SyncSum {
    public static func of(_ log: SyncLog, _ lines: [SyncSumLine]) -> String {
        let sorted = lines.map { Array(line(log, $0).utf8) }.sorted { $0.lexicographicallyPrecedes($1) }
        var bytes: [UInt8] = []
        for (index, line) in sorted.enumerated() {
            if index > 0 { bytes.append(0x0A) }
            bytes.append(contentsOf: line)
        }
        return Sha256.digest(bytes).map { byte in
            let hex = String(byte, radix: 16)
            return byte < 16 ? "0" + hex : hex
        }.joined()
    }

    private static func line(_ log: SyncLog, _ line: SyncSumLine) -> String {
        switch log {
        case .records: "\(line.part.rawValue)\t\(line.id)\t\(line.mark)"
        case .history: line.id
        }
    }
}
