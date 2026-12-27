/// A test a generator made for one passage, ready to ask: its level and what it asks.
public struct PlannedTest: Hashable, Sendable {
    public let passageId: String
    public let level: TestLevel
    public let question: TestQuestion

    public init(passageId: String, level: TestLevel, question: TestQuestion) {
        self.passageId = passageId
        self.level = level
        self.question = question
    }
}
