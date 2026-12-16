/// How many of a passage's latest tests in a row were passed with no error at its highest level
/// or above. The count stops at the first test that was not. Generators ask only a part of the
/// passage once there is such a run.
public enum PerfectRun {
    public static func of(_ history: [HistoryEntry], _ passage: Passage) -> Int {
        let newestFirst = PassageList.stable(history.filter { $0.passageId == passage.id }) { $0.createdAt > $1.createdAt }
        return newestFirst.prefix(while: { counts($0, passage) }).count
    }

    /// Whether `test` keeps the perfect run of `passage`: passed with no error at its highest
    /// level or above.
    public static func counts(_ test: HistoryEntry, _ passage: Passage) -> Bool {
        test.level.passageLevel >= passage.maxLevel && test.errorCount == 0
    }
}
