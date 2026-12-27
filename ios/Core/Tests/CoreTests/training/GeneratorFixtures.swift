import Core

/// Passages, history and inputs the generator tests share.
enum GeneratorFixtures {
    /// Whether `history` has a test of the passage in a session other than the one given, from
    /// `from` to `until`, both included.
    static func testedElsewhere(_ history: [HistoryEntry]) -> TestedElsewhere {
        { passageId, sessionId, from, until in
            history.contains { $0.passageId == passageId && $0.sessionId != sessionId && (from...until).contains($0.createdAt) }
        }
    }

    /// Enough seeds that every branch a generator takes by chance is taken.
    static let seeds = 0..<300

    static let longText =
        "For God so loved the world, that he gave his only begotten Son. "
        + "That whosoever believeth in him should not perish, but have everlasting life. "
        + "For God sent not his Son into the world to condemn the world. "
        + "But that the world through him might be saved."

    static func passage(
        _ id: String,
        _ address: Address,
        translationId: String? = ShippedTranslations.kjv,
        text: String? = nil,
        maxLevel: PassageLevel = .one,
        deleted: Bool = false
    ) throws -> Passage {
        try Passage(
            id: id, updatedAt: 1, deleted: deleted, createdAt: 1, translationId: translationId,
            address: address, text: text ?? "Text of \(id). It has two sentences.", level: maxLevel, maxLevel: maxLevel
        )
    }

    static func entry(
        _ passageId: String,
        _ createdAt: Int64,
        _ level: TestLevel = .l10,
        errorCount: Int = 0,
        wrongAddresses: [Address] = [],
        wrongWords: [WrongWord] = []
    ) -> HistoryEntry {
        HistoryEntry(
            id: "h\(passageId)\(createdAt)", createdAt: createdAt, sessionId: "s", passageId: passageId, level: level,
            tries: [TestTry(startedAt: createdAt - 1, finishedAt: createdAt)], question: TestQuestion(), errorCount: errorCount,
            wrongAddresses: wrongAddresses, wrongWords: wrongWords
        )
    }

    /// A perfect run of `length` tests at `level` for `passageId`.
    static func perfectRun(_ passageId: String, _ length: Int = 1, _ level: TestLevel = .l10) -> [HistoryEntry] {
        (0..<length).map { entry(passageId, Int64($0 + 1), level) }
    }

    static func input(_ passages: [Passage], _ history: [HistoryEntry] = [], seed: Int = 0) -> TestInput {
        TestInput(passages, history, textOf: { $0.text }, random: SeededRandom(seed: Int32(seed)))
    }
}
