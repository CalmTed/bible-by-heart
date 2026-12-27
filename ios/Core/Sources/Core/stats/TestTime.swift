/// How long a test took, in milliseconds: every try at it added up. A try whose clock went
/// backwards counts as no time rather than taking time away.
extension HistoryEntry {
    func timeMs() -> Int64 { Core.timeMs(tries) }
}

/// How long a test with `tries` took, as `HistoryEntry.timeMs` counts it.
func timeMs(_ tries: [TestTry]) -> Int64 {
    tries.reduce(0) { $0 + max(0, $1.finishedAt - $1.startedAt) }
}
